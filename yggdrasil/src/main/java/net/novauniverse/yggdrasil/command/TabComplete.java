package net.novauniverse.yggdrasil.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Maps a handler method to one or more argument positions on a command path. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Repeatable(TabCompletes.class)
public @interface TabComplete {
    /**
     * Command path relative to the root, or empty for the root command.
     *
     * @return command path
     */
    String value() default "";

    /**
     * Zero-based argument index to complete, or -1 to handle any position.
     *
     * @return argument index, or {@code -1} for every argument
     */
    int argument() default -1;
}

