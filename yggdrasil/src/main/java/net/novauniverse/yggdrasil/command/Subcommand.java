package net.novauniverse.yggdrasil.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.bukkit.permissions.PermissionDefault;

/** Declares a command path for a handler method. An empty value is the root command. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Subcommand {
    /** Space-separated path relative to the root, or empty for the root command. */
    String value() default "";

    /** Explicit permission node, or empty to derive one from the command path. */
    String permission() default "";

    /** Human-readable description of this command route. */
    String description() default "";

    /** Permission description, inheriting the root description when empty. */
    String permissionDescription() default "";

    /** Default access policy for this route's permission. */
    PermissionDefault permissionDefault() default PermissionDefault.OP;
}


