package net.novauniverse.yggdrasil.utils;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Fluent builder for Paper item stacks.
 * <p>
 * Builders created from an existing stack work on a clone, and {@link #build()} returns a fresh
 * clone so changes to the result do not mutate the builder.
 */
public class ItemBuilder<B extends ItemBuilder<B>> {
    private final ItemStack item;

    /** Creates a builder for one item of the specified material. */
    public ItemBuilder(Material material) {
        this.item = new ItemStack(Objects.requireNonNull(material, "material"));
    }

    /** Creates a builder from a clone of the supplied item stack. */
    public ItemBuilder(ItemStack itemStack) {
        this.item = Objects.requireNonNull(itemStack, "itemStack").clone();
    }

    /** Sets the stack amount. Amounts must be positive. */
    public B amount(int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("Item amount must be positive: " + amount);
        }
        item.setAmount(amount);
        return self();
    }

    /** Sets the item's Adventure display name. */
    public B name(Component name) {
        Objects.requireNonNull(name, "name");
        editMeta(meta -> meta.displayName(name));
        return self();
    }

    /** Replaces the item's lore with the supplied Adventure components. */
    public B lore(List<Component> lore) {
        List<Component> loreCopy = List.copyOf(Objects.requireNonNull(lore, "lore"));
        editMeta(meta -> meta.lore(loreCopy));
        return self();
    }

    /** Adds one Adventure component to the item's lore. */
    public B addLore(Component line) {
        Objects.requireNonNull(line, "line");
        editMeta(meta -> {
            List<Component> existingLore = meta.lore();
            List<Component> updatedLore = existingLore == null
                    ? new ArrayList<>()
                    : new ArrayList<>(existingLore);
            updatedLore.add(line);
            meta.lore(updatedLore);
        });
        return self();
    }

    /** Removes all lore from the item. */
    public B clearLore() {
        editMeta(meta -> meta.lore(List.of()));
        return self();
    }

    /** Adds an enchantment, respecting the enchantment's level restrictions. */
    public B enchant(Enchantment enchantment, int level) {
        return enchant(enchantment, level, false);
    }

    /**
     * Adds an enchantment.
     *
     * @param enchantment enchantment to add
     * @param level enchantment level
     * @param ignoreLevelRestriction whether levels outside the enchantment's normal range are allowed
     */
    public B enchant(Enchantment enchantment, int level, boolean ignoreLevelRestriction) {
        Objects.requireNonNull(enchantment, "enchantment");
        editMeta(meta -> meta.addEnchant(enchantment, level, ignoreLevelRestriction));
        return self();
    }

    /** Removes an enchantment from the item. */
    public B removeEnchant(Enchantment enchantment) {
        Objects.requireNonNull(enchantment, "enchantment");
        editMeta(meta -> meta.removeEnchant(enchantment));
        return self();
    }

    /** Adds item flags to the item. */
    public B flags(ItemFlag... flags) {
        Objects.requireNonNull(flags, "flags");
        for (ItemFlag flag : flags) {
            Objects.requireNonNull(flag, "flag");
        }
        editMeta(meta -> meta.addItemFlags(flags));
        return self();
    }

    /** Removes item flags from the item. */
    public B removeFlags(ItemFlag... flags) {
        Objects.requireNonNull(flags, "flags");
        for (ItemFlag flag : flags) {
            Objects.requireNonNull(flag, "flag");
        }
        editMeta(meta -> meta.removeItemFlags(flags));
        return self();
    }

    /** Sets whether the item is unbreakable. */
    public B unbreakable(boolean unbreakable) {
        editMeta(meta -> meta.setUnbreakable(unbreakable));
        return self();
    }

    /** Applies custom changes to the item's metadata. */
    public B editMeta(Consumer<ItemMeta> editor) {
        Objects.requireNonNull(editor, "editor");
        editMetaInternal(editor);
        return self();
    }

    /** Returns a copy of the item stack built so far. */
    public ItemStack build() {
        return item.clone();
    }

    private void editMetaInternal(Consumer<ItemMeta> editor) {
        if (!item.editMeta(editor)) {
            throw new IllegalStateException("Material does not support item metadata: " + item.getType());
        }
    }

    protected final <M extends ItemMeta> void editTypedMeta(Class<M> metaType, Consumer<M> editor) {
        Objects.requireNonNull(metaType, "metaType");
        Objects.requireNonNull(editor, "editor");
        editMetaInternal(meta -> {
            if (!metaType.isInstance(meta)) {
                throw new IllegalStateException("Material " + item.getType()
                        + " does not support " + metaType.getSimpleName() + ".");
            }
            editor.accept(metaType.cast(meta));
        });
    }

    @SuppressWarnings("unchecked")
    protected final B self() {
        return (B) this;
    }

    private static Material requireMetaMaterial(Material material, Class<? extends ItemMeta> metaType) {
        Material value = Objects.requireNonNull(material, "material");
        ItemMeta meta = new ItemStack(value).getItemMeta();
        if (!metaType.isInstance(meta)) {
            throw new IllegalArgumentException(value + " does not provide " + metaType.getSimpleName() + ".");
        }
        return value;
    }

    /** Builder for a player head with an optional owner or custom skin texture. */
    public static final class PlayerHead extends ItemBuilder<PlayerHead> {
        public PlayerHead() {
            super(Material.PLAYER_HEAD);
        }

        /** Sets the owning player profile. The supplied profile is cloned. */
        public PlayerHead profile(PlayerProfile profile) {
            PlayerProfile profileCopy = Objects.requireNonNull(profile, "profile").clone();
            editTypedMeta(SkullMeta.class, meta -> meta.setPlayerProfile(profileCopy));
            return this;
        }

        /** Sets the head owner from an offline player. */
        public PlayerHead owner(OfflinePlayer player) {
            Objects.requireNonNull(player, "player");
            editTypedMeta(SkullMeta.class, meta -> {
                if (!meta.setOwningPlayer(player)) {
                    throw new IllegalArgumentException("Could not set player head owner: " + player.getUniqueId());
                }
            });
            return this;
        }

        /**
         * Applies an unsigned Mojang textures profile property encoded as Base64.
         *
         * @param base64Texture encoded value of the profile's {@code textures} property
         */
        public PlayerHead texture(String base64Texture) {
            return texture(base64Texture, null);
        }

        /** Applies a Base64 texture property with its Mojang signature. */
        public PlayerHead texture(String base64Texture, String signature) {
            String texture = Objects.requireNonNull(base64Texture, "base64Texture");
            if (texture.isBlank()) {
                throw new IllegalArgumentException("Base64 texture cannot be blank.");
            }
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
            ProfileProperty property = signature == null
                    ? new ProfileProperty("textures", texture)
                    : new ProfileProperty("textures", texture, signature);
            profile.setProperty(property);
            return profile(profile);
        }
    }

    /** Builder for a written book. */
    public static final class Book extends ItemBuilder<Book> {
        public Book() {
            super(Material.WRITTEN_BOOK);
        }

        public Book title(Component title) {
            editTypedMeta(BookMeta.class, meta -> meta.title(Objects.requireNonNull(title, "title")));
            return this;
        }

        public Book author(Component author) {
            editTypedMeta(BookMeta.class, meta -> meta.author(Objects.requireNonNull(author, "author")));
            return this;
        }

        public Book pages(List<Component> pages) {
            List<Component> pageCopy = List.copyOf(Objects.requireNonNull(pages, "pages"));
            editTypedMeta(BookMeta.class, meta -> meta.pages(pageCopy));
            return this;
        }

        public Book addPage(Component page) {
            Objects.requireNonNull(page, "page");
            editTypedMeta(BookMeta.class, meta -> meta.addPages(page));
            return this;
        }

        public Book generation(BookMeta.Generation generation) {
            Objects.requireNonNull(generation, "generation");
            editTypedMeta(BookMeta.class, meta -> meta.setGeneration(generation));
            return this;
        }
    }

    /** Builder for potions, splash potions, and lingering potions. */
    public static final class Potion extends ItemBuilder<Potion> {
        public Potion() {
            this(Material.POTION);
        }

        public Potion(Material material) {
            super(requireMetaMaterial(material, PotionMeta.class));
        }

        public Potion baseType(PotionType type) {
            Objects.requireNonNull(type, "type");
            editTypedMeta(PotionMeta.class, meta -> meta.setBasePotionType(type));
            return this;
        }

        public Potion color(Color color) {
            editTypedMeta(PotionMeta.class, meta -> meta.setColor(Objects.requireNonNull(color, "color")));
            return this;
        }

        public Potion effect(PotionEffect effect, boolean overwrite) {
            Objects.requireNonNull(effect, "effect");
            editTypedMeta(PotionMeta.class, meta -> meta.addCustomEffect(effect, overwrite));
            return this;
        }

        public Potion effect(PotionEffect effect) {
            return effect(effect, true);
        }

        public Potion removeEffect(PotionEffectType effectType) {
            Objects.requireNonNull(effectType, "effectType");
            editTypedMeta(PotionMeta.class, meta -> meta.removeCustomEffect(effectType));
            return this;
        }

        public Potion clearEffects() {
            editTypedMeta(PotionMeta.class, PotionMeta::clearCustomEffects);
            return this;
        }
    }

    /** Builder for an enchanted book with stored enchantments. */
    public static final class EnchantedBook extends ItemBuilder<EnchantedBook> {
        public EnchantedBook() {
            super(Material.ENCHANTED_BOOK);
        }

        public EnchantedBook storedEnchant(Enchantment enchantment, int level) {
            return storedEnchant(enchantment, level, false);
        }

        public EnchantedBook storedEnchant(Enchantment enchantment, int level, boolean ignoreLevelRestriction) {
            Objects.requireNonNull(enchantment, "enchantment");
            editTypedMeta(EnchantmentStorageMeta.class,
                    meta -> meta.addStoredEnchant(enchantment, level, ignoreLevelRestriction));
            return this;
        }

        public EnchantedBook removeStoredEnchant(Enchantment enchantment) {
            Objects.requireNonNull(enchantment, "enchantment");
            editTypedMeta(EnchantmentStorageMeta.class, meta -> meta.removeStoredEnchant(enchantment));
            return this;
        }
    }

    /** Builder for leather armor pieces. */
    public static final class LeatherArmor extends ItemBuilder<LeatherArmor> {
        public LeatherArmor() {
            this(Material.LEATHER_CHESTPLATE);
        }

        public LeatherArmor(Material material) {
            super(requireLeatherArmorMaterial(material));
        }

        public LeatherArmor color(Color color) {
            editTypedMeta(LeatherArmorMeta.class, meta -> meta.setColor(Objects.requireNonNull(color, "color")));
            return this;
        }

        private static Material requireLeatherArmorMaterial(Material material) {
            Material value = Objects.requireNonNull(material, "material");
            return switch (value) {
                case LEATHER_HELMET, LEATHER_CHESTPLATE, LEATHER_LEGGINGS, LEATHER_BOOTS -> value;
                default -> throw new IllegalArgumentException("Not a leather armor material: " + value);
            };
        }
    }
}




