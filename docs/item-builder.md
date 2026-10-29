# ItemBuilder

Yggdrasil provides `net.novauniverse.yggdrasil.utils.ItemBuilder`, a fluent utility for creating and editing Paper `ItemStack` instances. Item names, lore, and book text use Adventure `Component` values.

## Basic items

Create a builder from a material, chain the options you need, and call `build()` to get the finished stack:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

ItemStack sword = new ItemBuilder<>(Material.DIAMOND_SWORD)
        .amount(1)
        .name(Component.text("Explorer's Blade"))
        .addLore(Component.text("A well-traveled weapon"))
        .build();
```

`amount(int)` requires a positive amount. The material must support item metadata to use metadata methods such as `name`, `lore`, and `unbreakable`; otherwise, the builder throws `IllegalStateException`.

## Names and lore

Use `name(Component)` to set a display name. `lore(List<Component>)` replaces all lore, `addLore(Component)` appends a line, and `clearLore()` removes all lore:

```java
import java.util.List;

ItemStack menuItem = new ItemBuilder<>(Material.COMPASS)
        .name(Component.text("Return to Lobby"))
        .lore(List.of(
                Component.text("Click to return"),
                Component.text("Your progress will be saved")
        ))
        .build();

ItemStack updatedItem = new ItemBuilder<>(menuItem)
        .addLore(Component.text("Available now"))
        .build();
```

## Enchantments, flags, and metadata

`enchant(enchantment, level)` respects the enchantment's normal level restrictions. Pass `true` as the third argument to allow levels outside the normal range. Enchantments can be removed with `removeEnchant`. Item flags can be added or removed in batches:

```java
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;

ItemStack enchantedSword = new ItemBuilder<>(Material.DIAMOND_SWORD)
        .name(Component.text("Silent Edge"))
        .enchant(Enchantment.SHARPNESS, 5)
        .flags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES)
        .unbreakable(true)
        .build();
```

For metadata that does not have a dedicated builder method, `editMeta(Consumer<ItemMeta>)` lets you edit the item's metadata directly:

```java
ItemStack customItem = new ItemBuilder<>(Material.PAPER)
        .name(Component.text("Custom Token"))
        .editMeta(meta -> meta.setUnbreakable(true))
        .build();
```

## Building from an existing stack

`new ItemBuilder<>(itemStack)` clones the provided stack before editing it. `build()` always returns another fresh clone, so changing the result does not mutate the builder's internal item. This is useful when creating variants of an existing stack:

```java
ItemStack original = new ItemBuilder<>(Material.GOLDEN_APPLE)
        .name(Component.text("Golden Apple"))
        .build();

ItemStack special = new ItemBuilder<>(original)
        .name(Component.text("Special Golden Apple"))
        .addLore(Component.text("Limited edition"))
        .build();
```

## Player heads

`ItemBuilder.PlayerHead` creates a player head. Set an offline-player owner, a Paper player profile, or a Base64-encoded `textures` property. A texture signature is optional:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.bukkit.OfflinePlayer;
import org.bukkit.Bukkit;

import java.util.UUID;

OfflinePlayer owner = Bukkit.getOfflinePlayer(UUID.randomUUID());
ItemStack ownedHead = new ItemBuilder.PlayerHead()
        .owner(owner)
        .name(Component.text("Player head"))
        .build();

// Replace these placeholders with the actual Base64 textures property and its signature.
String base64Texture = "BASE64_TEXTURE_VALUE";
String signature = "TEXTURE_SIGNATURE";
ItemStack customHead = new ItemBuilder.PlayerHead()
        .texture(base64Texture, signature)
        .build();
```

For an unsigned texture property, use `.texture(base64Texture)`. To apply an existing Paper `PlayerProfile`, use `.profile(profile)`. The builder clones the supplied profile before applying it.

## Written books

`ItemBuilder.Book` creates a written book. Set its title and author, then add pages individually or pass a list of pages:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

ItemStack book = new ItemBuilder.Book()
        .title(Component.text("Field Notes"))
        .author(Component.text("Aventurer"))
        .addPage(Component.text("Day 1: The journey begins."))
        .addPage(Component.text("Day 2: We found the old road."))
        .build();
```

Use `pages(List<Component>)` to replace all pages and `generation(BookMeta.Generation)` to set the book generation.

## Potions

`ItemBuilder.Potion` defaults to a regular potion. Its material constructor also supports potion materials with potion metadata, such as splash and lingering potions. Configure a base potion type, color, and optional custom effects:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

ItemStack potion = new ItemBuilder.Potion(Material.SPLASH_POTION)
        .baseType(PotionType.STRENGTH)
        .color(Color.fromRGB(180, 40, 220))
        .effect(new PotionEffect(PotionEffectType.SPEED, 20 * 60, 1))
        .build();
```

Call `effect(effect, false)` to avoid replacing an existing custom effect of the same type. `removeEffect(type)` removes a specific effect type; `clearEffects()` removes all custom effects. The supplied material must support potion metadata or construction fails with `IllegalArgumentException`.

## Enchanted books

`ItemBuilder.EnchantedBook` adds stored enchantments to an enchanted book. As with regular enchantments, the optional boolean controls whether normal level restrictions are ignored:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;

ItemStack enchantedBook = new ItemBuilder.EnchantedBook()
        .storedEnchant(Enchantment.SHARPNESS, 5)
        .storedEnchant(Enchantment.UNBREAKING, 3)
        .build();
```

Use `removeStoredEnchant(enchantment)` to remove a stored enchantment.

## Leather armor

`ItemBuilder.LeatherArmor` defaults to a leather chestplate, or accepts a leather helmet, chestplate, leggings, or boots. Use `color(Color)` to dye it:

```java
import net.novauniverse.yggdrasil.utils.ItemBuilder;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

ItemStack dyedBoots = new ItemBuilder.LeatherArmor(Material.LEATHER_BOOTS)
        .color(Color.fromRGB(30, 120, 80))
        .name(Component.text("Forest Boots"))
        .build();
```

Passing a non-leather armor material throws `IllegalArgumentException`.

