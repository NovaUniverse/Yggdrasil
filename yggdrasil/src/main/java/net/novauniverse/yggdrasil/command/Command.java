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
    String value();

    String[] aliases() default {};

    String description() default "";

    /** Optional permission inherited by its subcommands. */
    String permission() default "";

    String permissionDescription() default "";

    PermissionDefault permissionDefault() default PermissionDefault.OP;
}

