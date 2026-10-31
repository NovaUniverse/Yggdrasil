package net.novauniverse.yggdrasil.command;

import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.Plugin;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.server.PluginDisableEvent;
import org.jspecify.annotations.NonNull;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;

/** Registers annotation-driven command handlers directly in Paper's CommandMap. */
public final class CommandManager implements Listener, AutoCloseable {
    private final Yggdrasil plugin;
    private final Map<Plugin, List<RegisteredCommands>> registrations = new HashMap<>();
    private boolean closed;

    /**
     * Creates the manager and listens for owner-plugin shutdowns.
     *
     * @param plugin Yggdrasil plugin instance that owns the manager
     */
    public CommandManager(Yggdrasil plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Registers a handler owned by Yggdrasil itself.
     *
     * @param handler command-handler instance
     * @return handle that can unregister this registration
     */
    public CommandRegistration register(Object handler) {
        return register(plugin, handler);
    }

    /**
     * Registers a handler on behalf of a plugin; it is unregistered when that plugin disables.
     *
     * @param owner plugin that owns the handler and commands
     * @param handler command-handler instance
     * @return handle that can unregister this registration
     */
    public synchronized CommandRegistration register(Plugin owner, Object handler) {
        ensureOpen();
        ensureMainThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(handler, "handler");
        if (!owner.isEnabled()) {
            throw new IllegalStateException("Cannot register commands for a disabled plugin: " + owner.getName());
        }

        RegisteredCommands registered = inspect(owner, handler);
        registerPermissions(registered);
        try {
            boolean registeredWithoutFallback = this.plugin.getNmsMapper()
                    .registerCommand(owner.getName().toLowerCase(Locale.ROOT), registered.command);
            registered.commandRegistered = true;
            if (!registeredWithoutFallback) {
                plugin.getLogger().warning("Command /" + registered.command.getName()
                        + " was registered with a fallback prefix because its label or alias is already in use.");
            }
            plugin.getYggdrasilLogger().debug("Command", "Registered /" + registered.command.getName()
                    + " for " + owner.getName()
                    + (registeredWithoutFallback ? "." : " using a fallback prefix."));
        } catch (RuntimeException | Error exception) {
            unregister(registered);
            throw exception;
        }

        registrations.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(registered);
        return new CommandRegistration(this, registered);
    }

    /**
     * Unregisters all commands owned by the plugin that is shutting down.
     *
     * @param event plugin-disable event
     */
    @EventHandler
    public synchronized void onPluginDisable(PluginDisableEvent event) {
        List<RegisteredCommands> ownerRegistrations = registrations.remove(event.getPlugin());
        if (ownerRegistrations != null) {
            ownerRegistrations.forEach(this::unregister);
        }
    }

    /** Removes a command and permissions created for its registration. */
    synchronized void unregister(RegisteredCommands registered) {
        if (!plugin.getServer().isPrimaryThread()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> unregister(registered));
            return;
        }
        if (registered.commandRegistered) {
            this.plugin.getNmsMapper().unregisterCommand(registered.command);
            registered.commandRegistered = false;
            plugin.getYggdrasilLogger().debug("Command", "Unregistered /" + registered.command.getName()
                    + " for " + registered.owner.getName() + ".");
        }
        for (Permission permission : registered.createdPermissions) {
            if (plugin.getServer().getPluginManager().getPermission(permission.getName()) == permission) {
                plugin.getServer().getPluginManager().removePermission(permission);
            }
        }
        List<RegisteredCommands> ownerRegistrations = registrations.get(registered.owner);
        if (ownerRegistrations != null) {
            ownerRegistrations.remove(registered);
            if (ownerRegistrations.isEmpty()) {
                registrations.remove(registered.owner);
            }
        }
    }

    /** Unregisters all managed commands and listeners. */
    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        registrations.values().stream().flatMap(Collection::stream).toList().forEach(this::unregister);
        registrations.clear();
        HandlerList.unregisterAll(this);
    }

    /** Validates handler annotations and builds the command routes and completions. */
    private RegisteredCommands inspect(Plugin owner, Object handler) {
        Command declaration = handler.getClass().getAnnotation(Command.class);
        if (declaration == null) {
            throw new IllegalArgumentException(handler.getClass().getName() + " is missing @Command.");
        }
        String root = validateCommandName(declaration.value(), "command label");
        List<String> aliases = Arrays.stream(declaration.aliases())
                .map(alias -> validateCommandName(alias, "command alias"))
                .distinct()
                .toList();
        String rootPermission = declaration.permission().isBlank() ? null : declaration.permission().trim();
        String rootPermissionDescription = declaration.permissionDescription().trim();
        RegisteredCommands registered = new RegisteredCommands(owner, handler);
        Map<String, Route> routes = new LinkedHashMap<>();
        for (Method method : handler.getClass().getDeclaredMethods()) {
            Subcommand subcommand = method.getAnnotation(Subcommand.class);
            if (subcommand == null) {
                continue;
            }
            validateHandlerMethod(method, false);
            List<String> path = pathTokens(subcommand.value());
            String routeKey = String.join(" ", path);
            boolean hasSubcommandPermission = !subcommand.permission().isBlank();
            String routePermission = hasSubcommandPermission
                    ? permissionName(subcommand.permission(), owner, root + "." + routeKey.replace(' ', '.'))
                    : rootPermission != null ? rootPermission : permissionName("", owner,
                            root + (routeKey.isEmpty() ? "" : "." + routeKey.replace(' ', '.')));
            String permissionDescription = subcommand.permissionDescription().isBlank()
                    ? rootPermissionDescription
                    : subcommand.permissionDescription().trim();
            if (permissionDescription.isBlank()) {
                permissionDescription = "Yggdrasil command permission";
            }
            PermissionDefault permissionDefault = hasSubcommandPermission || rootPermission == null
                    ? subcommand.permissionDefault()
                    : declaration.permissionDefault();
            Route route = new Route(path, routePermission, method);
            if (routes.putIfAbsent(routeKey, route) != null) {
                throw new IllegalArgumentException("Duplicate command route @" + root + " " + routeKey + ".");
            }
            registered.addPermission(new PermissionDefinition(permissionDescription, permissionDefault), routePermission);
        }
        if (routes.isEmpty()) {
            throw new IllegalArgumentException("No @Subcommand methods found in " + handler.getClass().getName() + ".");
        }
        registered.routes = routes;
        for (Method method : handler.getClass().getDeclaredMethods()) {
            for (TabComplete completion : method.getAnnotationsByType(TabComplete.class)) {
                validateHandlerMethod(method, true);
                List<String> path = pathTokens(completion.value());
                Route route = routes.get(String.join(" ", path));
                if (route == null) {
                    throw new IllegalArgumentException("Tab completion method " + method.getName()
                            + " references an unknown command route: " + completion.value());
                }
                if (completion.argument() < -1) {
                    throw new IllegalArgumentException("Tab completion argument index must be -1 or greater.");
                }
                route.completions.add(new Completion(method, completion.argument()));
            }
        }
        registered.command = new HandlerCommand(root, aliases, declaration.description(), registered);
        return registered;
    }

    /** Registers permissions declared by the inspected handler when not already present. */
    private void registerPermissions(RegisteredCommands registered) {
        for (Map.Entry<String, PermissionDefinition> entry : registered.permissions.entrySet()) {
            String permissionName = entry.getKey();
            if (plugin.getServer().getPluginManager().getPermission(permissionName) != null) {
                continue;
            }
            PermissionDefinition definition = entry.getValue();
            Permission permission = new Permission(permissionName, definition.description(), definition.defaultValue());
            plugin.getServer().getPluginManager().addPermission(permission);
            registered.createdPermissions.add(permission);
        }
    }

    /** Validates supported handler signatures before they are exposed as commands. */
    private void validateHandlerMethod(Method method, boolean completion) {
        if (Modifier.isStatic(method.getModifiers())) {
            throw new IllegalArgumentException("Command handler methods must not be static: " + method.getName());
        }
        method.setAccessible(true);
        for (Class<?> parameter : method.getParameterTypes()) {
            if (parameter != CommandSender.class && parameter != String[].class) {
                throw new IllegalArgumentException("Unsupported parameter type " + parameter.getName() + " on "
                        + method.getName() + "; use CommandSender and/or String[].");
            }
        }
        if (completion && !List.class.isAssignableFrom(method.getReturnType())) {
            throw new IllegalArgumentException("Tab completion method must return List<String>: " + method.getName());
        }
        if (!completion && method.getReturnType() != void.class && method.getReturnType() != boolean.class
                && method.getReturnType() != Boolean.class) {
            throw new IllegalArgumentException("Command method must return void or boolean: " + method.getName());
        }
    }

    /** Normalizes and validates a command label, alias, or route token. */
    private static String validateCommandName(String name, String description) {
        String normalized = Objects.requireNonNull(name, description).trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.contains(" ") || normalized.contains(":")) {
            throw new IllegalArgumentException("Invalid " + description + ": " + name);
        }
        return normalized;
    }

    /** Splits and validates a space-separated command path. */
    private static List<String> pathTokens(String path) {
        if (path == null || path.isBlank()) {
            return List.of();
        }
        return Arrays.stream(path.trim().split("\\s+"))
                .map(token -> validateCommandName(token, "subcommand token"))
                .toList();
    }

    /** Resolves an explicit permission name or derives one from its owner and path. */
    private static String permissionName(String configured, Plugin owner, String defaultPath) {
        if (!configured.isBlank()) {
            return configured.trim();
        }
        return owner.getName().toLowerCase(Locale.ROOT) + ".command." + defaultPath.toLowerCase(Locale.ROOT);
    }

    /** Throws if command registration is attempted after shutdown. */
    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The Yggdrasil command manager is closed.");
        }
    }

    /** Throws when a command lifecycle operation is not on the server thread. */
    private void ensureMainThread() {
        if (!plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Commands must be registered on the server's main thread.");
        }
    }

    /** Bukkit command adapter that dispatches execution and completion to a handler. */
    private static final class HandlerCommand extends org.bukkit.command.Command {
        private final RegisteredCommands registered;

        /** Creates the Bukkit representation for one registered root command. */
        private HandlerCommand(String name, List<String> aliases, String description, RegisteredCommands registered) {
            super(name, description, "/" + name, aliases);
            this.registered = registered;
        }

        /** Resolves and invokes the matching permitted route. */
        @Override
        public boolean execute(@NonNull CommandSender sender, @NonNull String commandLabel,
                               @NonNull String @NonNull [] args) {
            List<String> input = Arrays.asList(args);
            Route route = registered.resolve(input);
            if (route == null) {
                sender.sendMessage("Unknown subcommand.");
                return true;
            }
            if (!sender.hasPermission(route.permission)) {
                sender.sendMessage("You do not have permission to use this command.");
                return true;
            }
            String[] remaining = input.subList(route.path.size(), input.size()).toArray(String[]::new);
            try {
                Object result = invoke(route.method, registered.handler, sender, remaining);
                return !(result instanceof Boolean success) || success;
            } catch (ReflectiveOperationException | RuntimeException exception) {
                registered.owner.getLogger().severe("Error executing /" + getName() + " " + String.join(" ", route.path));
                registered.owner.getLogger().log(Level.SEVERE, "Command execution failed.", exception);
                sender.sendMessage("An error occurred while executing this command.");
                return true;
            }
        }

        /** Collects permitted route labels and handler-provided suggestions. */
        @Override
        public @NonNull List<String> tabComplete(@NonNull CommandSender sender, @NonNull String alias,
                                                 @NonNull String @NonNull [] args) {
            List<String> input = Arrays.asList(args);
            String partial = args.length == 0 ? "" : args[args.length - 1];
            int completeCount = Math.max(0, args.length - 1);
            List<String> suggestions = new ArrayList<>();
            for (Route route : registered.routes.values()) {
                if (!sender.hasPermission(route.permission)) {
                    continue;
                }
                if (completeCount < route.path.size() && prefixMatches(route.path, input, completeCount)) {
                    String next = route.path.get(completeCount);
                    if (next.regionMatches(true, 0, partial, 0, partial.length())) {
                        suggestions.add(next);
                    }
                }
                if (!prefixMatches(route.path, input, route.path.size())) {
                    continue;
                }
                int argumentIndex = args.length - route.path.size() - 1;
                if (argumentIndex < 0) {
                    continue;
                }
                for (Completion completion : route.completions) {
                    if (completion.argument == -1 || completion.argument == argumentIndex) {
                        Object result;
                        try {
                            String[] routeArgs = Arrays.copyOfRange(args, route.path.size(), args.length);
                            result = invoke(completion.method, registered.handler, sender, routeArgs);
                        } catch (ReflectiveOperationException | RuntimeException exception) {
                            registered.owner.getLogger().warning("Tab completion failed for /" + getName() + ": " + exception);
                            continue;
                        }
                        if (result instanceof Collection<?> values) {
                            for (Object value : values) {
                                if (value != null && value.toString().regionMatches(true, 0, partial, 0, partial.length())) {
                                    suggestions.add(value.toString());
                                }
                            }
                        }
                    }
                }
            }
            return suggestions.stream().distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        }

        /** Returns whether the first {@code count} input tokens match the route path. */
        private boolean prefixMatches(List<String> path, List<String> input, int count) {
            if (input.size() < count) {
                return false;
            }
            for (int i = 0; i < count; i++) {
                if (!path.get(i).equalsIgnoreCase(input.get(i))) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Invokes a handler method with the supported sender and argument parameters. */
    private static Object invoke(Method method, Object handler, CommandSender sender, String[] args)
            throws ReflectiveOperationException {
        List<Object> parameters = new ArrayList<>();
        for (Class<?> parameter : method.getParameterTypes()) {
            parameters.add(parameter == CommandSender.class ? sender : args);
        }
        try {
            return method.invoke(handler, parameters.toArray());
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw exception;
        }
    }

    /** Stores a command path, its permission, handler method, and completions. */
    private static final class Route {
        private final List<String> path;
        private final String permission;
        private final Method method;
        private final List<Completion> completions = new ArrayList<>();

        /** Creates a route from its parsed path and handler metadata. */
        private Route(List<String> path, String permission, Method method) {
            this.path = path;
            this.permission = permission;
            this.method = method;
        }
    }

    /** Associates a completion handler with its argument position. */
    private record Completion(Method method, int argument) {
    }

    /** Holds the description and default policy for a command permission. */
    private record PermissionDefinition(String description, PermissionDefault defaultValue) {
    }

    /** Mutable registration state shared by the command adapter and manager. */
    static final class RegisteredCommands {
        private final Plugin owner;
        private final Object handler;
        private Map<String, Route> routes;
        private final Map<String, PermissionDefinition> permissions = new LinkedHashMap<>();
        private final List<Permission> createdPermissions = new ArrayList<>();
        private HandlerCommand command;
        private boolean commandRegistered;

        /** Creates registration state for a plugin-owned handler instance. */
        private RegisteredCommands(Plugin owner, Object handler) {
            this.owner = owner;
            this.handler = handler;
        }

        /** Adds a permission definition, rejecting conflicting duplicate declarations. */
        private void addPermission(PermissionDefinition definition, String permissionName) {
            PermissionDefinition existing = permissions.putIfAbsent(permissionName, definition);
            if (existing != null && !existing.equals(definition)) {
                throw new IllegalArgumentException("Permission '" + permissionName
                        + "' has conflicting descriptions or defaults in this command handler.");
            }
        }

        /** Returns the matching route with the longest path, if one exists. */
        private Route resolve(List<String> input) {
            return routes.values().stream()
                    .filter(route -> route.path.size() <= input.size())
                    .filter(route -> {
                        for (int i = 0; i < route.path.size(); i++) {
                            if (!route.path.get(i).equalsIgnoreCase(input.get(i))) {
                                return false;
                            }
                        }
                        return true;
                    })
                    .max(Comparator.comparingInt(route -> route.path.size()))
                    .orElse(null);
        }
    }
}


