package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public record OpenTribalBuildingPayload(
        int queenEntityId,
        String queenTitle,
        String tribeName,
        boolean autonomousBuildingEnabled,
        int designatedBuilderCount,
        int prosperity,
        int villageTierLevel,
        boolean builtCampfire,
        int builtTents,
        int builtFarms,
        int builtStorehouses,
        int builtWatchtowers,
        int tribeMemberCount,
        boolean hasActiveProject,
        String activeProjectName,
        int activeProjectProgress,
        String activeMissingItemName,
        int defaultVariantOrdinal,
        List<StructureData> structures
) implements CustomPacketPayload {

    public record PreviewBlock(byte relX, byte relY, byte relZ, int blockStateId) {
        public static final StreamCodec<ByteBuf, PreviewBlock> STREAM_CODEC = StreamCodec.of(
                (buf, b) -> {
                    buf.writeByte(b.relX());
                    buf.writeByte(b.relY());
                    buf.writeByte(b.relZ());
                    buf.writeInt(b.blockStateId());
                },
                buf -> new PreviewBlock(buf.readByte(), buf.readByte(), buf.readByte(), buf.readInt())
        );
    }

    public record MaterialInfo(int itemId, int requiredCount, int availableCount) {
        public ItemStack getItemStack() {
            Item item = BuiltInRegistries.ITEM.byId(this.itemId);
            return new ItemStack(item != null ? item : Items.AIR);
        }

        public static final StreamCodec<ByteBuf, MaterialInfo> STREAM_CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeInt(m.itemId());
                    buf.writeInt(m.requiredCount());
                    buf.writeInt(m.availableCount());
                },
                buf -> new MaterialInfo(buf.readInt(), buf.readInt(), buf.readInt())
        );
    }

    public record StructureData(
            int typeOrdinal,
            int variantOrdinal,
            String displayName,
            int width,
            int height,
            int length,
            boolean unlocked,
            String lockReason,
            List<MaterialInfo> materials,
            List<PreviewBlock> blocks
    ) {
        public static final StreamCodec<ByteBuf, StructureData> STREAM_CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeByte(s.typeOrdinal());
                    buf.writeByte(s.variantOrdinal());
                    ByteBufCodecs.STRING_UTF8.encode(buf, s.displayName());
                    buf.writeByte(s.width());
                    buf.writeByte(s.height());
                    buf.writeByte(s.length());
                    buf.writeBoolean(s.unlocked());
                    ByteBufCodecs.STRING_UTF8.encode(buf, s.lockReason());

                    buf.writeInt(s.materials().size());
                    for (MaterialInfo mat : s.materials()) {
                        MaterialInfo.STREAM_CODEC.encode(buf, mat);
                    }

                    buf.writeInt(s.blocks().size());
                    for (PreviewBlock blk : s.blocks()) {
                        PreviewBlock.STREAM_CODEC.encode(buf, blk);
                    }
                },
                buf -> {
                    int typeOrd = buf.readByte();
                    int variantOrd = buf.readByte();
                    String name = ByteBufCodecs.STRING_UTF8.decode(buf);
                    int w = buf.readByte();
                    int h = buf.readByte();
                    int l = buf.readByte();
                    boolean unl = buf.readBoolean();
                    String reason = ByteBufCodecs.STRING_UTF8.decode(buf);

                    int matCount = buf.readInt();
                    List<MaterialInfo> mats = new ArrayList<>(matCount);
                    for (int i = 0; i < matCount; i++) {
                        mats.add(MaterialInfo.STREAM_CODEC.decode(buf));
                    }

                    int blkCount = buf.readInt();
                    List<PreviewBlock> blks = new ArrayList<>(blkCount);
                    for (int i = 0; i < blkCount; i++) {
                        blks.add(PreviewBlock.STREAM_CODEC.decode(buf));
                    }

                    return new StructureData(typeOrd, variantOrd, name, w, h, l, unl, reason, mats, blks);
                }
        );
    }

    public static final Type<OpenTribalBuildingPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "open_tribal_building"));

    public static final StreamCodec<ByteBuf, OpenTribalBuildingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeInt(p.queenEntityId());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.queenTitle());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.tribeName());
                buf.writeBoolean(p.autonomousBuildingEnabled());
                buf.writeByte(p.designatedBuilderCount());
                buf.writeInt(p.prosperity());
                buf.writeByte(p.villageTierLevel());
                buf.writeBoolean(p.builtCampfire());
                buf.writeByte(p.builtTents());
                buf.writeByte(p.builtFarms());
                buf.writeByte(p.builtStorehouses());
                buf.writeByte(p.builtWatchtowers());
                buf.writeByte(p.tribeMemberCount());
                buf.writeBoolean(p.hasActiveProject());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.activeProjectName());
                buf.writeByte(p.activeProjectProgress());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.activeMissingItemName());
                buf.writeByte(p.defaultVariantOrdinal());

                buf.writeInt(p.structures().size());
                for (StructureData sd : p.structures()) {
                    StructureData.STREAM_CODEC.encode(buf, sd);
                }
            },
            buf -> {
                int qId = buf.readInt();
                String qTitle = ByteBufCodecs.STRING_UTF8.decode(buf);
                String tName = ByteBufCodecs.STRING_UTF8.decode(buf);
                boolean auto = buf.readBoolean();
                int builders = buf.readByte();
                int prosp = buf.readInt();
                int tier = buf.readByte();
                boolean campfire = buf.readBoolean();
                int tents = buf.readByte();
                int farms = buf.readByte();
                int stores = buf.readByte();
                int towers = buf.readByte();
                int members = buf.readByte();
                boolean hasAct = buf.readBoolean();
                String actName = ByteBufCodecs.STRING_UTF8.decode(buf);
                int actProg = buf.readByte();
                String actMissing = ByteBufCodecs.STRING_UTF8.decode(buf);
                int defVariant = buf.readByte();

                int structCount = buf.readInt();
                List<StructureData> structs = new ArrayList<>(structCount);
                for (int i = 0; i < structCount; i++) {
                    structs.add(StructureData.STREAM_CODEC.decode(buf));
                }

                return new OpenTribalBuildingPayload(
                        qId, qTitle, tName, auto, builders, prosp, tier,
                        campfire, tents, farms, stores, towers, members,
                        hasAct, actName, actProg, actMissing, defVariant, structs
                );
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
