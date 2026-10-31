package net.novauniverse.yggdrasil.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.bukkit.permissions.PermissionDefault;

/** Declares a command root on a command-handler class. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Command {
    /**
     * Primary command label.
     *
     * @return root command label
     */
    String value();

    /**
     * Alternate labels accepted for this command.
     *
     * @return command aliases
     */
    String[] aliases() default {};

    /**
     * Human-readable description of the command.
     *
     * @return command description
     */
    String description() default "";

    /**
     * Optional permission inherited by its subcommands.
     *
     * @return inherited permission name, or an empty string to derive one
     */
    String permission() default "";

    /**
     * Permission description used when registering the inherited permission.
     *
     * @return permission description
     */
    String permissionDescription() default "";

    /**
     * Default access policy for the command's inherited permission.
     *
     * @return default permission policy
     */
    PermissionDefault permissionDefault() default PermissionDefault.OP;
}

