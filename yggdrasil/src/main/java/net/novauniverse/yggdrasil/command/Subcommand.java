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
    String value() default "";

    String permission() default "";

    String description() default "";

    String permissionDescription() default "";

    PermissionDefault permissionDefault() default PermissionDefault.OP;
}


