package net.novauniverse.yggdrasil.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Container for repeated {@link TabComplete} annotations on one handler method. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface TabCompletes {
    /**
     * The tab-completion declarations attached to the method.
     *
     * @return tab-completion declarations
     */
    TabComplete[] value();
}

