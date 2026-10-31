package net.novauniverse.yggdrasil.module;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a module for discovery by {@link ModuleManager#scanForModules}. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface AutoLoad {
    /**
     * Whether discovery should also enable the module after registration.
     *
     * @return {@code true} to enable discovered modules after registration
     */
    boolean autoEnable() default false;
}

