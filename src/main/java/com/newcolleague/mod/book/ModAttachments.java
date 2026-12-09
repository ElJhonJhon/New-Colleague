package com.newcolleague.mod.book;

import com.newcolleague.mod.NewColleagueMod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NewColleagueMod.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BookProgressionData>> BOOK_PROGRESSION =
            ATTACHMENT_TYPES.register("book_progression", () -> AttachmentType.builder(BookProgressionData::createDefault)
                    .serialize(BookProgressionData.MAP_CODEC)
                    .copyOnDeath()
                    .build());
}
