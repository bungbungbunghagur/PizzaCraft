package com.pizzatower;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Transient per-entity data, replacing Forge's persistent NBT map (removed in 1.20.5+).
 * These are deliberately not serialized: grab/contact bookkeeping only has to live for
 * as long as the entity is loaded.
 */
public final class PTAttachments {
    private PTAttachments() {
    }

    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, PizzaTowerMod.MODID);

    /** Marks an entity as grabbed/hidden by Peppino. */
    public static final Supplier<AttachmentType<Boolean>> HELD = TYPES.register("held",
            () -> AttachmentType.builder(() -> false).build());

    /** Last game time this entity was hit by a Mach/roll contact. */
    public static final Supplier<AttachmentType<Long>> CONTACT = TYPES.register("contact",
            () -> AttachmentType.builder(() -> 0L).build());

    /** Last game time this entity was hit by a super jump. */
    public static final Supplier<AttachmentType<Long>> SJUMP = TYPES.register("sjump",
            () -> AttachmentType.builder(() -> 0L).build());
}
