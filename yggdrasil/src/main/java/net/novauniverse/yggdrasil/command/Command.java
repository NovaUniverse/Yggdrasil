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
    /** Primary command label. */
    String value();

    /** Alternate labels accepted for this command. */
    String[] aliases() default {};

    /** Human-readable description of the command. */
    String description() default "";

    /** Optional permission inherited by its subcommands. */
    String permission() default "";

    /** Permission description used when registering the inherited permission. */
    String permissionDescription() default "";

    /** Default access policy for the command's inherited permission. */
    PermissionDefault permissionDefault() default PermissionDefault.OP;
}

