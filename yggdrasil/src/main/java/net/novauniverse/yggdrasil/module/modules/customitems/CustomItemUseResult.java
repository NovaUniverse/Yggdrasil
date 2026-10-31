package net.novauniverse.yggdrasil.module.modules.customitems;

/** Outcome returned by a custom item's use handler. */
public enum CustomItemUseResult {
    /** The interaction did not successfully use the item. */
    NOT_USED,
    /** The interaction successfully used the item. */
    USED
}
