package com.newcolleague.mod.village;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.item.BaculoItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Gestiona y audita los requisitos reales (Población, Almacén de comida, Minerales y Armería en cofres)
 * necesarios para que una tribu conquistada ascienda entre los diferentes rangos de VillageTier.
 */
public class VillageTierRequirements {

    public record RequirementEntry(Component description, int current, int required, boolean met) {
        public Component toFormattedComponent() {
            String check = met ? "§a[✓] " : "§c[✗] ";
            String color = met ? "§e" : "§7";
            return Component.literal(check + color)
                    .append(description)
                    .append(Component.literal(": §f" + current + "§7/§e" + required));
        }
    }

    public static class TierAuditResult {
        public final VillageTier currentTier;
        public final @Nullable VillageTier targetTier;
        public final boolean canAscend;
        public final List<RequirementEntry> requirements;
        public final String queenRank;

        public TierAuditResult(VillageTier currentTier, @Nullable VillageTier targetTier, boolean canAscend, List<RequirementEntry> requirements) {
            this(currentTier, targetTier, canAscend, requirements, "Reina");
        }

        public TierAuditResult(VillageTier currentTier, @Nullable VillageTier targetTier, boolean canAscend, List<RequirementEntry> requirements, String queenRank) {
            this.currentTier = currentTier;
            this.targetTier = targetTier;
            this.canAscend = canAscend;
            this.requirements = requirements;
            this.queenRank = (queenRank != null && !queenRank.isEmpty()) ? queenRank : "Reina";
        }

        public List<Component> toReportLines() {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("§6========================================"));
            lines.add(Component.translatable("tier_audit.newcolleaguemod.header").withStyle(ChatFormatting.YELLOW));
            lines.add(Component.translatable("tier_audit.newcolleaguemod.current_tier",
                    currentTier.getIcon(), currentTier.getDisplayNameComponent()));

            if (targetTier == null) {
                lines.add(Component.translatable("tier_audit.newcolleaguemod.max_tier",
                        currentTier.getDisplayNameComponent()));
                lines.add(Component.literal("§6========================================"));
                return lines;
            }

            lines.add(Component.translatable("tier_audit.newcolleaguemod.next_tier",
                    targetTier.getIcon(), targetTier.getDisplayNameComponent()));
            lines.add(Component.literal("§8----------------------------------------"));

            for (RequirementEntry entry : requirements) {
                lines.add(entry.toFormattedComponent());
            }

            lines.add(Component.literal("§8----------------------------------------"));
            if (canAscend) {
                lines.add(Component.translatable("tier_audit.newcolleaguemod.ready",
                        Component.translatable(BaculoItem.getQueenRankTranslationKey(this.queenRank))));
            } else {
                lines.add(Component.translatable("tier_audit.newcolleaguemod.not_ready"));
            }
            lines.add(Component.literal("§6========================================"));
            return lines;
        }
    }

    public static TierAuditResult audit(AbstractTribalEntity queen) {
        String queenRank = queen.getQueenRankBase();
        VillageTier current = queen.getVillageTier();
        VillageTier next = current.getNextTier();

        if (next == null) {
            return new TierAuditResult(current, null, false, List.of(), queenRank);
        }

        List<RequirementEntry> entries = new ArrayList<>();
        boolean allMet = true;

        // 1. Requisito de Conquista por el Jugador
        boolean isConquered = queen.isOwned();
        entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.conquered"), isConquered ? 1 : 0, 1, isConquered));
        if (!isConquered) allMet = false;

        // 2. Población y Vivienda
        int population = queen.getTribeMemberCount();
        int reqPop = switch (next) {
            case PROSPEROUS_VILLAGE -> 20;
            case ELITE_CITY -> 24;
            case NEW_EMPIRE -> 28;
            default -> 18;
        };
        boolean popMet = population >= reqPop;
        entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.population"), population, reqPop, popMet));
        if (!popMet) allMet = false;

        int bedsAssigned = countTribeMembersWithBeds(queen);
        boolean bedsMet = bedsAssigned >= reqPop;
        entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.beds"), bedsAssigned, reqPop, bedsMet));
        if (!bedsMet) allMet = false;

        // 3. Recursos en Almacén (Cofres comunales de la aldea)
        ChestsInventorySnapshot snapshot = scanVillageChests(queen);

        int reqFood = switch (next) {
            case PROSPEROUS_VILLAGE -> 64;
            case ELITE_CITY -> 128;
            case NEW_EMPIRE -> 256;
            default -> 32;
        };
        boolean foodMet = snapshot.processedFood >= reqFood;
        entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.food"), snapshot.processedFood, reqFood, foodMet));
        if (!foodMet) allMet = false;

        // Minerales específicos según el tier objetivo
        if (next == VillageTier.PROSPEROUS_VILLAGE) {
            int reqCopper = 32;
            boolean copperMet = snapshot.copperCount >= reqCopper;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.copper"), snapshot.copperCount, reqCopper, copperMet));
            if (!copperMet) allMet = false;
        } else if (next == VillageTier.ELITE_CITY) {
            int reqIron = 64;
            boolean ironMet = snapshot.ironCount >= reqIron;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.iron"), snapshot.ironCount, reqIron, ironMet));
            if (!ironMet) allMet = false;
        } else if (next == VillageTier.NEW_EMPIRE) {
            int reqDiamond = 16;
            boolean diaMet = snapshot.diamondCount >= reqDiamond;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.diamond"), snapshot.diamondCount, reqDiamond, diaMet));
            if (!diaMet) allMet = false;

            int reqGold = 32;
            boolean goldMet = snapshot.goldCount >= reqGold;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.gold"), snapshot.goldCount, reqGold, goldMet));
            if (!goldMet) allMet = false;

            int reqEmerald = 32;
            boolean emMet = snapshot.emeraldCount >= reqEmerald;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.emerald"), snapshot.emeraldCount, reqEmerald, emMet));
            if (!emMet) allMet = false;

            int rebels = countNearbyRebels(queen);
            boolean rebelsMet = rebels == 0;
            entries.add(new RequirementEntry(Component.translatable("tier_audit.newcolleaguemod.req.pacified"), rebels == 0 ? 1 : 0, 1, rebelsMet));
            if (!rebelsMet) allMet = false;
        }

        // 4. Armería en Almacén (Equipamiento previo almacenado en cofres)
        int targetEquipmentTier = next.getLevel();
        int reqArmorPieces = switch (next) {
            case PROSPEROUS_VILLAGE -> 8;   // 8 piezas de cobre / oro / malla
            case ELITE_CITY -> 12;          // 12 piezas de hierro
            case NEW_EMPIRE -> 8;           // 8 piezas de diamante
            default -> 4;
        };
        int currentArmor = snapshot.countArmorOfTier(targetEquipmentTier);
        boolean armorMet = currentArmor >= reqArmorPieces;
        Component armorName = Component.translatable("tier_audit.newcolleaguemod.req.armory_armor", getTierEquipmentMaterialComponent(targetEquipmentTier));
        entries.add(new RequirementEntry(armorName, currentArmor, reqArmorPieces, armorMet));
        if (!armorMet) allMet = false;

        int reqToolsWeapons = switch (next) {
            case PROSPEROUS_VILLAGE -> 8;   // 8 herramientas/armas de cobre u oro
            case ELITE_CITY -> 12;          // 12 herramientas/armas de hierro
            case NEW_EMPIRE -> 8;           // 8 herramientas/armas de diamante
            default -> 4;
        };
        int currentTools = snapshot.countToolsAndWeaponsOfTier(targetEquipmentTier);
        Component toolsName = Component.translatable("tier_audit.newcolleaguemod.req.armory_tools", getTierEquipmentMaterialComponent(targetEquipmentTier));
        boolean toolsMet = currentTools >= reqToolsWeapons;
        entries.add(new RequirementEntry(toolsName, currentTools, reqToolsWeapons, toolsMet));
        if (!toolsMet) allMet = false;

        return new TierAuditResult(current, next, allMet, entries, queenRank);
    }

    private static Component getTierEquipmentMaterialComponent(int tier) {
        return Component.translatable(switch (tier) {
            case 2 -> "tier_audit.newcolleaguemod.material.copper_gold";
            case 3 -> "tier_audit.newcolleaguemod.material.iron";
            case 4 -> "tier_audit.newcolleaguemod.material.diamond";
            default -> "tier_audit.newcolleaguemod.material.stone_wood";
        });
    }

    private static int countTribeMembersWithBeds(AbstractTribalEntity queen) {
        if (!(queen.level() instanceof ServerLevel sl)) return 0;
        String tribeName = queen.getTribeName();
        List<AbstractTribalEntity> members = sl.getEntitiesOfClass(
                AbstractTribalEntity.class,
                queen.getBoundingBox().inflate(64.0D),
                k -> k.isAlive() && (Objects.equals(k.getTribeName(), tribeName) || k == queen || k.getTribeQueen() == queen)
        );
        int withBeds = 0;
        for (AbstractTribalEntity m : members) {
            if (m.hasAssignedBed()) {
                withBeds++;
            }
        }
        return withBeds;
    }

    private static int countNearbyRebels(AbstractTribalEntity queen) {
        if (!(queen.level() instanceof ServerLevel sl)) return 0;
        String tribeName = queen.getTribeName();
        List<AbstractTribalEntity> rebels = sl.getEntitiesOfClass(
                AbstractTribalEntity.class,
                queen.getBoundingBox().inflate(64.0D),
                k -> k.isAlive() && k.isRebel() && Objects.equals(k.getTribeName(), tribeName)
        );
        return rebels.size();
    }

    public static class ChestsInventorySnapshot {
        public int processedFood = 0;
        public int ironCount = 0;
        public int copperCount = 0;
        public int goldCount = 0;
        public int diamondCount = 0;
        public int emeraldCount = 0;

        public final List<ItemStack> armorPieces = new ArrayList<>();
        public final List<ItemStack> toolsAndWeapons = new ArrayList<>();

        public int countArmorOfTier(int tier) {
            int count = 0;
            for (ItemStack s : armorPieces) {
                if (AbstractTribalEntity.getItemEquipmentTier(s) == tier) {
                    count += s.getCount();
                }
            }
            return count;
        }

        public int countToolsAndWeaponsOfTier(int tier) {
            int count = 0;
            for (ItemStack s : toolsAndWeapons) {
                if (AbstractTribalEntity.getItemEquipmentTier(s) == tier) {
                    count += s.getCount();
                }
            }
            return count;
        }
    }

    public static ChestsInventorySnapshot scanVillageChests(AbstractTribalEntity queen) {
        ChestsInventorySnapshot snapshot = new ChestsInventorySnapshot();
        if (!(queen.level() instanceof ServerLevel sl)) return snapshot;

        BlockPos center = queen.getCampCenterPos();
        if (center == null) center = queen.blockPosition();

        List<BlockPos> chests = AbstractTribalEntity.findNearbyUniqueChests(sl, center, 48, 12);
        for (BlockPos cp : chests) {
            Container container = KoboldGirlEntity.getChestContainer(sl, cp);
            if (container == null) continue;

            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (stack.isEmpty()) continue;

                // Comida procesada / lista
                if (isProcessedFood(stack)) {
                    snapshot.processedFood += stack.getCount();
                }

                // Minerales
                if (stack.is(Items.IRON_INGOT) || stack.is(Items.RAW_IRON)) {
                    snapshot.ironCount += stack.getCount();
                } else if (stack.is(Items.COPPER_INGOT) || stack.is(Items.RAW_COPPER)) {
                    snapshot.copperCount += stack.getCount();
                } else if (stack.is(Items.GOLD_INGOT) || stack.is(Items.RAW_GOLD)) {
                    snapshot.goldCount += stack.getCount();
                } else if (stack.is(Items.DIAMOND)) {
                    snapshot.diamondCount += stack.getCount();
                } else if (stack.is(Items.EMERALD)) {
                    snapshot.emeraldCount += stack.getCount();
                }

                // Armas, herramientas y armaduras
                if (isArmorItem(stack)) {
                    snapshot.armorPieces.add(stack);
                } else if (isToolOrWeaponItem(stack)) {
                    snapshot.toolsAndWeapons.add(stack);
                }
            }
        }
        return snapshot;
    }

    public static boolean isProcessedFood(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.has(DataComponents.FOOD)) {
            // Descartar carne cruda, ojos de araña, patatas venenosas, peces globo
            if (AbstractTribalEntity.isRawMeat(stack) || stack.is(Items.POISONOUS_POTATO)
                    || stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.PUFFERFISH)) {
                return false;
            }
            return true;
        }
        return false;
    }

    public static boolean isArmorItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.has(DataComponents.EQUIPPABLE) || AbstractTribalEntity.isAnyArmor(stack);
    }

    public static boolean isToolOrWeaponItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return AbstractTribalEntity.isWeapon(stack) || AbstractTribalEntity.isWorkTool(stack) || AbstractTribalEntity.isShield(stack);
    }
}
