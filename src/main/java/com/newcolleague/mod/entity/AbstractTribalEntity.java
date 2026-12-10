package com.newcolleague.mod.entity;

import com.newcolleague.mod.entity.ai.KoboldAlchemistGoal;
import com.newcolleague.mod.entity.ai.KoboldPathNavigation;
import com.newcolleague.mod.entity.mining.MinerMiningMode;
import com.newcolleague.mod.entity.mining.MinerTargetResource;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTarget;
import com.newcolleague.mod.item.BaculoEventHandler;
import com.newcolleague.mod.item.BaculoItem;
import com.newcolleague.mod.menu.KoboldGirlMenu;
import com.newcolleague.mod.network.OpenQueenDialoguePayload;
import com.newcolleague.mod.network.OpenTribalBuildingPayload;
import com.newcolleague.mod.network.TribalBuildingActionPayload;
import com.newcolleague.mod.sound.ModSounds;
import com.newcolleague.mod.village.KoboldVillageDataTracker;
import com.newcolleague.mod.village.NbtStructureLoader;
import com.newcolleague.mod.village.QueenRoleManager;
import com.newcolleague.mod.village.VillageProject;
import com.newcolleague.mod.village.VillageTier;
import com.newcolleague.mod.village.VillageTierRequirements;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

public abstract class AbstractTribalEntity extends PathfinderMob implements Merchant {
   public static final String TAG_UNDERSTANDS_LANGUAGE = "understands_kobold_language";
   public static final String TAG_TEACHER_TRIBE_PREFIX = "kobold_teacher_tribe_";
   public static final String TAG_MET_TRIBE_PREFIX = "kobold_met_tribe_";
   private static final EntityDataAccessor<Integer> DATA_FOOD_LEVEL = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Float> DATA_SATURATION_LEVEL = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Boolean> DATA_IS_EATING = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_IS_QUEEN = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<String> DATA_TRIBE_NAME = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<Boolean> DATA_IS_REBEL = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_IS_PURGING = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_IS_IN_POWER_STRUGGLE = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Boolean> DATA_IS_SURVIVOR_QUEEN = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<String> DATA_PROFESSION = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<String> DATA_OWNER_UUID = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<String> DATA_COMMAND_STANCE = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<String> DATA_CUSTOM_GIVEN_NAME = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<Integer> DATA_PROFESSION_TIER = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_WEAPON_SPECIALTY = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_PROFESSION_XP = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_PROSPERITY = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_VILLAGE_TIER = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> DATA_IS_REINCARNATING = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Boolean> DATA_IS_DOWNED_QUEEN = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_IS_MARKED_FOR_EXECUTION = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Integer> DATA_TRIBE_VARIANT = SynchedEntityData.defineId(AbstractTribalEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> DATA_IS_SPECTATING_DUEL = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Boolean> DATA_HAS_EXPEDITION_REWARD = SynchedEntityData.defineId(
      AbstractTribalEntity.class, EntityDataSerializers.BOOLEAN
   );
   private final List<ItemStack> pendingExpeditionItems = new ArrayList<>();
   private @Nullable ScoutExpeditionTarget pendingExpeditionTarget = null;
   private boolean pendingExpeditionDriedGhast = false;
   private @Nullable VillageProject activeVillageProject = null;
   private int builtStructuresCount = 0;
   private int builtTentsCount = 0;
   private int builtFarmsCount = 0;
   private int builtStorehousesCount = 0;
   private int builtWatchtowersCount = 0;
   private int designatedBuilderCount = 2;
   private boolean autonomousBuildingEnabled = false;
   private boolean canTillWildLand = false;
   private @Nullable Integer villageOrientationAngle = null;
   private @Nullable BlockPos campCenterPos = null;
   private final List<NbtStructureLoader.VillagePlot> occupiedVillagePlots = new ArrayList<>();
   private @Nullable Item villageProjectMissingItem = null;
   private int inaugurationFestivalTicks = 0;
   private @Nullable BlockPos inaugurationCenterPos = null;
   private String inaugurationStructureName = "";
   private NbtStructureLoader.@Nullable StructureType inaugurationStructureType = null;
   private @Nullable Boolean designatedAttackCreepers = null;
   private @Nullable Boolean designatedAttackEndermans = null;
   private @Nullable BlockPos guardPosition = null;
   private long lastTributeTime = 0L;
   private final SimpleContainer inventory = new SimpleContainer(27);

   public static final int FARMER_TARGET_STACK_SIZE = 64;

   public static class FarmerSurplusRecord {
      public int compostUsed = 0;
      public int feedUsed = 0;
      public int storeUsed = 0;

      public void reset() {
         this.compostUsed = 0;
         this.feedUsed = 0;
         this.storeUsed = 0;
      }
   }

   private final Map<Item, FarmerSurplusRecord> farmerSurplusTracker = new ConcurrentHashMap<>();
   private static final Map<BlockPos, UUID> CLAIMED_BEDS = new ConcurrentHashMap<>();
   private static final Map<BlockPos, AbstractTribalEntity.ChestCategory> CLAIMED_CHEST_PURPOSES = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> LAST_AURA_GREETING_TICK = new ConcurrentHashMap<>();
   private BlockPos assignedBedPos = null;
   private static final Map<UUID, UUID> CLAIMED_ARMOR_STANDS = new ConcurrentHashMap<>();
   private UUID assignedArmorStandUUID = null;
   private boolean needsArmorRetrieval = false;
   public static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private boolean needsMorningWalk = false;
   private boolean wasSleepingTime = false;
   private float exhaustionLevel = 0.0F;
   private int hungerTickTimer = 0;
   private int healthRegenTimer = 0;
   private int starvationTimer = 0;
   private ItemStack currentEatingItem = ItemStack.EMPTY;
   private FoodProperties currentEatingFood = null;
   private int eatAnimationTicks = 0;
   private int eatCooldown = 0;
   private int sleepCooldown = 0;
   private boolean isHarvesting = false;
   private boolean isApproachingBaculo = false;
   private boolean isStaringAtBaculo = false;
   private int reprimandCooldown = 0;
   private int reprimandedCooldown = 0;
   private UUID patrolSquadLeaderUUID = null;
   private int patrolSquadId = 0;
   private int patrolSquadTotalGroups = 1;
   private int patrolSquadIndexInGroup = 0;
   private int patrolSquadSize = 1;
   public int patrolSquadUpdateCooldown = 0;
   private boolean isInspectingSentry = false;
   protected @Nullable UUID avengeQueenKillerUUID = null;
   protected int powerStruggleDelayTicks = 0;
   protected @Nullable String pendingPowerStruggleTribe = null;
   protected @Nullable Vec3 pendingPowerStruggleCenter = null;
   private int reincarnationTicksRemaining = 0;
   private @Nullable String pendingReincarnatedQueenRank = null;
   private @Nullable String pendingReincarnatedQueenName = null;
   private @Nullable UUID reincarnationInitiatorPlayerUUID = null;
   private @Nullable AbstractTribalEntity forcedReprimandTarget = null;
   private static final String[] FEMININE_TRIBE_ROOTS = new String[]{
      "Garras", "Escamas", "Colas", "Lanzas", "Sombras", "Rocas", "Espinas", "Grutas", "Cavernas", "Llamas", "Furias", "Sendas", "Crestas", "Alas", "Fosas"
   };
   private static final String[] MASCULINE_TRIBE_ROOTS = new String[]{
      "Colmillos",
      "Ojos",
      "Huesos",
      "Cuernos",
      "Minerales",
      "Túneles",
      "Cráneos",
      "Vástagos",
      "Picos",
      "Gusanos",
      "Ecos",
      "Montes",
      "Fangos",
      "Hierros",
      "Fuegos"
   };
   private static final String[] COMMON_TRIBE_DESCRIPTORS = new String[]{
      "de Fuego",
      "de Hierro",
      "de Piedra",
      "de Obsidiana",
      "del Trueno",
      "del Abismo",
      "de Cristal",
      "de Oro",
      "de Ceniza",
      "del Pantano",
      "del Volcán",
      "de Sangre",
      "del Desierto",
      "de la Noche",
      "del Sol",
      "de Magma"
   };
   private static final String[] FEMININE_TRIBE_ADJECTIVES = new String[]{
      "Doradas",
      "Plateadas",
      "Rojas",
      "Negras",
      "Nocturnas",
      "Feroces",
      "Ancestrales",
      "Profundas",
      "Carmesíes",
      "Silenciosas",
      "Salvajes",
      "Brillantes",
      "Oscuras",
      "Gélidas",
      "Ocultas"
   };
   private static final String[] MASCULINE_TRIBE_ADJECTIVES = new String[]{
      "Dorados",
      "Plateados",
      "Rojos",
      "Negros",
      "Nocturnos",
      "Feroces",
      "Ancestrales",
      "Profundos",
      "Carmesíes",
      "Silenciosos",
      "Salvajes",
      "Brillantes",
      "Oscuros",
      "Gélidos",
      "Ocultos"
   };
   private @Nullable UUID playerDuelTargetUUID = null;
   private @Nullable Vec3 duelArenaCenter = null;
   private long lastGreetedDay = -1L;
   private int eyeContactGreetingTicks = 0;
   private int greetingStareTicks = 0;
   private int greetingStareCooldown = 0;
   private boolean pacifistRouteChosen = false;
   protected @Nullable MerchantOffers pacifistOffers = null;
   private int completedPacifistTrades = 0;
   private @Nullable Player tradingPlayer = null;
   public static final Set<String> WITNESSED_BACULO_TRIBES = Collections.synchronizedSet(new HashSet<>());
   protected boolean tribeWitnessedBaculo = false;
   private int baculoStareCooldown = 0;
   private @Nullable Double manualTargetY = null;
   private @Nullable BlockPos miningZonePos = null;
   private MinerMiningMode minerMiningMode = MinerMiningMode.STRUCTURED;
   private MinerTargetResource minerTargetResource = MinerTargetResource.ALL;
   private UUID lastSlainTargetUUID = null;
   private int lastSlainTargetTick = -1;

   public AbstractTribalEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
      super(entityType, level);
      this.setCanPickUpLoot(true);
      this.setPathfindingMalus(PathType.LAVA, -1.0F);
      this.setPathfindingMalus(PathType.FIRE, -1.0F);
      this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 16.0F);
      this.setPathfindingMalus(PathType.DAMAGING, -1.0F);
      this.setPathfindingMalus(PathType.DAMAGING_IN_NEIGHBOR, 16.0F);
      this.setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, 20.0F);
      this.setPathfindingMalus(PathType.POWDER_SNOW, -1.0F);
      this.setPathfindingMalus(PathType.WATER, 16.0F);
      this.setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
   }

   protected abstract AbstractTribalEntity createSubdita(ServerLevelAccessor var1);

   public static Builder createTribalAttributes() {
      return PathfinderMob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, 20.0)
         .add(Attributes.MOVEMENT_SPEED, 0.28)
         .add(Attributes.ATTACK_DAMAGE, 3.0)
         .add(Attributes.ARMOR, 2.0)
         .add(Attributes.STEP_HEIGHT, 1.0)
         .add(Attributes.FOLLOW_RANGE, 32.0);
   }

   public void triggerAttackAnimation(ItemStack weapon) {
   }

   public void triggerSpearAttackAnimation() {
   }

   public void triggerMagicFireAnimation() {
   }

   public void triggerMagicFangLineaAnimation() {
   }

   public void triggerMagicFangCirculoAnimation() {
   }

   public void triggerMagicLaserAnimation() {
   }

   public void triggerMagicIdiomaAnimation() {
   }

   public boolean understandsLanguage(Player player) {
      return true;
   }

   public void speakToPlayer(ServerPlayer player) {
   }

   public void speakRebelToPlayer(ServerPlayer player) {
   }

   public void interactWithBaculo(ServerPlayer player) {
   }

   public void updatePacifistOfferForPlayer(@Nullable Player player) {
   }

   public MerchantOffers createPacifistOffers() {
      return new MerchantOffers();
   }

   public boolean canFightKobold(AbstractTribalEntity other) {
      return this.canFightTribal(other);
   }

   public boolean canTillWildLand() {
      return this.canTillWildLand;
   }

   public void setCanTillWildLand(boolean canTill) {
      this.canTillWildLand = canTill;
   }

   public boolean canEngageCreeper() {
      return this.isOwned() && this.designatedAttackCreepers != null
         ? this.designatedAttackCreepers
         : this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT
            || this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS
            || this.isAnyQueen();
   }

   public boolean canEngageEnderman() {
      return this.isOwned() && this.designatedAttackEndermans != null ? this.designatedAttackEndermans : false;
   }

   public @Nullable Boolean getDesignatedAttackCreepers() {
      return this.designatedAttackCreepers;
   }

   public void setDesignatedAttackCreepers(@Nullable Boolean value) {
      this.designatedAttackCreepers = value;
   }

   public @Nullable Boolean getDesignatedAttackEndermans() {
      return this.designatedAttackEndermans;
   }

   public void setDesignatedAttackEndermans(@Nullable Boolean value) {
      this.designatedAttackEndermans = value;
   }

   public int getDesignatedBuilderCount() {
      return Math.max(1, Math.min(5, this.designatedBuilderCount));
   }

   public void setDesignatedBuilderCount(int count) {
      this.designatedBuilderCount = Math.max(1, Math.min(5, count));
   }

   public boolean isAutonomousBuildingEnabled() {
      return this.autonomousBuildingEnabled;
   }

   public void setAutonomousBuildingEnabled(boolean enabled) {
      this.autonomousBuildingEnabled = enabled;
   }

   public int getVillageOrientationAngle() {
      if (this.villageOrientationAngle == null) {
         int hash = this.hasTribe() ? this.getTribeName().hashCode() : this.getUUID().hashCode();
         int step = Math.floorMod(hash, 4);
         this.villageOrientationAngle = step * 90;
      }

      return this.villageOrientationAngle;
   }

   public void setVillageOrientationAngle(int angle) {
      this.villageOrientationAngle = Math.floorMod(angle, 360);
   }

   public int getBuiltStructuresCount(NbtStructureLoader.StructureType type) {
      int plotCount = 0;

      for (NbtStructureLoader.VillagePlot plot : this.occupiedVillagePlots) {
         if (plot.structureType() == type) {
            plotCount++;
         }
      }

      if (plotCount > 0) {
         return plotCount;
      }

      return switch (type) {
         case CAMPFIRE_BASE -> this.builtStructuresCount > 0 ? 1 : 0;
         case TENT -> this.builtTentsCount;
         case FARM -> this.builtFarmsCount;
         case STOREHOUSE -> this.builtStorehousesCount;
         case WATCHTOWER -> this.builtWatchtowersCount;
      };
   }

   public boolean hasBuiltStructure(NbtStructureLoader.StructureType type) {
      return this.getBuiltStructuresCount(type) > 0;
   }

   public List<NbtStructureLoader.VillagePlot> getOccupiedVillagePlots() {
      return this.occupiedVillagePlots;
   }

   public void addOccupiedVillagePlot(NbtStructureLoader.VillagePlot plot) {
      this.occupiedVillagePlots.add(plot);
   }

   public @Nullable Item getVillageProjectMissingItem() {
      return this.villageProjectMissingItem;
   }

   public void setVillageProjectMissingItem(@Nullable Item item) {
      this.villageProjectMissingItem = item;
   }

   public static boolean isBedGloballyClaimed(BlockPos pos) {
      return pos != null && CLAIMED_BEDS.containsKey(pos);
   }

   public static void resetGlobalData() {
      CLAIMED_BEDS.clear();
      CLAIMED_CHEST_PURPOSES.clear();
      LAST_AURA_GREETING_TICK.clear();
      CLAIMED_ARMOR_STANDS.clear();
      WITNESSED_BACULO_TRIBES.clear();
   }

   public int getReprimandCooldown() {
      return this.reprimandCooldown;
   }

   public void setReprimandCooldown(int cd) {
      this.reprimandCooldown = cd;
   }

   public int getReprimandedCooldown() {
      return this.reprimandedCooldown;
   }

   public void setReprimandedCooldown(int cd) {
      this.reprimandedCooldown = cd;
   }

   public @Nullable AbstractTribalEntity getForcedReprimandTarget() {
      return this.forcedReprimandTarget;
   }

   public void setForcedReprimandTarget(@Nullable AbstractTribalEntity target) {
      this.forcedReprimandTarget = target;
   }

   public void stopSleeping() {
      super.stopSleeping();
      if (this.hasAssignedBed()) {
         this.needsMorningWalk = true;
      }

      if (this.doesAssignedArmorStandHaveArmor()) {
         this.needsArmorRetrieval = true;
      }
   }

   public void setNeedsMorningWalk(boolean needs) {
      this.needsMorningWalk = needs;
   }

   public boolean isNeedsMorningWalk() {
      return this.needsMorningWalk;
   }

   public int getSleepCooldown() {
      return this.sleepCooldown;
   }

   public void setSleepCooldown(int sleepCooldown) {
      this.sleepCooldown = sleepCooldown;
   }

   public boolean isHarvesting() {
      return this.isHarvesting;
   }

   public void setHarvesting(boolean harvesting) {
      this.isHarvesting = harvesting;
   }

   protected PathNavigation createNavigation(Level level) {
      return new KoboldPathNavigation(this, level);
   }

   public int getMaxFallDistance() {
      return 2;
   }

   public float getWalkTargetValue(BlockPos pos, LevelReader level) {
      if (isNearDangerousDrop(level, pos, 2)) {
         return -1000.0F;
      } else if (isNearHazard(level, pos, 2)) {
         return -1000.0F;
      } else if (!level.getFluidState(pos).is(FluidTags.WATER) && !level.getFluidState(pos.below()).is(FluidTags.WATER)) {
         return isDirtPath(level, pos) ? 25.0F : 10.0F;
      } else {
         return -500.0F;
      }
   }

   private boolean isClimbingOrApproachingLadder() {
      BlockPos pos = this.blockPosition();
      if (this.onClimbable()
         || this.level().getBlockState(pos).is(BlockTags.CLIMBABLE)
         || this.level().getBlockState(pos.below()).is(BlockTags.CLIMBABLE)) {
         return true;
      }

      Path path = this.getNavigation().getPath();
      if (path != null && !path.isDone()) {
         int nextIdx = path.getNextNodeIndex();
         int limit = Math.min(nextIdx + 3, path.getNodeCount());
         for (int i = nextIdx; i < limit; i++) {
            Node n = path.getNode(i);
            BlockPos nPos = new BlockPos(n.x, n.y, n.z);
            if (this.level().getBlockState(nPos).is(BlockTags.CLIMBABLE)
               || this.level().getBlockState(nPos.below()).is(BlockTags.CLIMBABLE)) {
               return true;
            }
         }
      }

      return false;
   }

   protected Vec3 maybeBackOffFromEdge(Vec3 delta, MoverType moverType) {
      if (!this.level().isClientSide() && this.onGround() && !(delta.y > 0.0) && (moverType == MoverType.SELF || moverType == MoverType.PLAYER)) {
         if (this.isClimbingOrApproachingLadder()) {
            return delta;
         }
         double maxSafeDrop = 2.05;
         double deltaX = delta.x;
         double deltaZ = delta.z;
         double stepX = Math.signum(deltaX) * 0.05;
         double stepZ = Math.signum(deltaZ) * 0.05;

         while (deltaX != 0.0 && this.canFallAtLeast(deltaX, 0.0, maxSafeDrop)) {
            if (Math.abs(deltaX) <= 0.05) {
               deltaX = 0.0;
               break;
            }

            deltaX -= stepX;
         }

         while (deltaZ != 0.0 && this.canFallAtLeast(0.0, deltaZ, maxSafeDrop)) {
            if (Math.abs(deltaZ) <= 0.05) {
               deltaZ = 0.0;
               break;
            }

            deltaZ -= stepZ;
         }

         while (deltaX != 0.0 && deltaZ != 0.0 && this.canFallAtLeast(deltaX, deltaZ, maxSafeDrop)) {
            if (Math.abs(deltaX) <= 0.05) {
               deltaX = 0.0;
            } else {
               deltaX -= stepX;
            }

            if (Math.abs(deltaZ) <= 0.05) {
               deltaZ = 0.0;
            } else {
               deltaZ -= stepZ;
            }
         }

         return new Vec3(deltaX, delta.y, deltaZ);
      } else {
         return delta;
      }
   }

   private boolean canFallAtLeast(double deltaX, double deltaZ, double minHeight) {
      AABB boundingBox = this.getBoundingBox();
      return this.level()
         .noCollision(
            this,
            new AABB(
               boundingBox.minX + 1.0E-7 + deltaX,
               boundingBox.minY - minHeight - 1.0E-7,
               boundingBox.minZ + 1.0E-7 + deltaZ,
               boundingBox.maxX - 1.0E-7 + deltaX,
               boundingBox.minY,
               boundingBox.maxZ - 1.0E-7 + deltaZ
            )
         );
   }

   public boolean isPushable() {
      return !this.isSleeping() && !this.isDownedQueen() && !this.isSpectatingDuel() && super.isPushable();
   }

   public void push(Entity entity) {
      if (!this.isSleeping() && !this.isDownedQueen() && !this.isSpectatingDuel()) {
         super.push(entity);
      }
   }

   public void push(double xa, double ya, double za) {
      if (!this.isSleeping() && !this.isDownedQueen() && !this.isSpectatingDuel()) {
         super.push(xa, ya, za);
      }
   }

   public void push(Vec3 vec) {
      if (!this.isSleeping() && !this.isDownedQueen() && !this.isSpectatingDuel()) {
         super.push(vec);
      }
   }

   public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect) {
      if (!this.isSleeping() && !this.isDownedQueen() && !this.isSpectatingDuel()) {
         super.knockback(power, xd, zd, source, damage, comesFromEffect);
      }
   }

   public boolean canBeAffected(MobEffectInstance effectInstance) {
      return this.isSpectatingDuel() ? false : super.canBeAffected(effectInstance);
   }

   public void aiStep() {
      if (this.isSleeping() || this.isReincarnating()) {
         this.setDeltaMovement(Vec3.ZERO);
      }

      super.aiStep();
      if (this.isSleeping() || this.isReincarnating()) {
         this.setDeltaMovement(Vec3.ZERO);
      }

      if (this.level().isClientSide() && this.isReincarnating()) {
         this.yRotO = this.yRotO + (this.random.nextFloat() - 0.5F) * 10.0F;
         this.setYRot(this.getYRot() + (this.random.nextFloat() - 0.5F) * 10.0F);
         this.setYHeadRot(this.getYHeadRot() + (this.random.nextFloat() - 0.5F) * 15.0F);
         this.setYBodyRot(this.yBodyRot + (this.random.nextFloat() - 0.5F) * 12.0F);
      }

      if (!this.level().isClientSide() && this.isAlive() && this.hasPendingExpeditionReward()) {
         if (this.tickCount % 25 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.4, this.getZ(), 3, 0.25, 0.25, 0.25, 0.04);
         }
         if (this.tickCount % 20 == 0 && this.level() instanceof ServerLevel sl) {
            UUID ownerId = this.getOwnerUUID();
            if (ownerId != null) {
               Player owner = sl.getServer().getPlayerList().getPlayer(ownerId);
               if (owner instanceof ServerPlayer sp && sp.isAlive() && sp.level() == sl && sp.distanceToSqr(this) <= 20.25) {
                  this.deliverPendingExpeditionRewards(sp);
               }
            }
         }
      }

      if (!this.level().isClientSide() && this.isAlive() && this.isInWall()) {
         this.pushOutOfSuffocatingBlock();
      }

      if (!this.level().isClientSide() && this.isAlive() && this.isPurging()) {
         if (BaculoEventHandler.isKoboldPurified(this.getUUID())) {
            BaculoEventHandler.applyPurification(this);
         } else {
            this.setTarget(null);
            Level var2;
            if (this.tickCount % 20 == 0 && (var2 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var2;
               sl.sendParticles(new DustParticleOptions(14229046, 1.2F), this.getX(), this.getY() + 0.9, this.getZ(), 3, 0.25, 0.35, 0.25, 0.02);
               sl.sendParticles(ParticleTypes.CRIMSON_SPORE, this.getX(), this.getY() + 0.9, this.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
            }
         }
      }

      if (!this.level().isClientSide() && this.isAnyQueen()) {
         if (this.inaugurationFestivalTicks > 0) {
            this.tickInaugurationFestival();
         }

         if (this.tickCount % 20 == 0) {
            this.serverVillageTick();
         }
      }
   }

   protected void pushOutOfSuffocatingBlock() {
      BlockPos currentPos = this.blockPosition();
      Direction[] var5;
      int var4 = (var5 = Direction.values()).length;

      for (int var3 = 0; var3 < var4; var3++) {
         Direction dir = var5[var3];
         if (dir.getAxis().isHorizontal()) {
            BlockPos neighbor = currentPos.relative(dir);
            if (!this.level().getBlockState(neighbor).isSuffocating(this.level(), neighbor)
               && !this.level().getBlockState(neighbor.above()).isSuffocating(this.level(), neighbor.above())) {
               this.teleportTo(neighbor.getX() + 0.5, this.getY(), neighbor.getZ() + 0.5);
               this.setDeltaMovement(this.getDeltaMovement().add(dir.getStepX() * 0.2, 0.1, dir.getStepZ() * 0.2));
               return;
            }
         }
      }

      BlockPos above = currentPos.above();
      if (!this.level().getBlockState(above).isSuffocating(this.level(), above)) {
         this.teleportTo(this.getX(), above.getY(), this.getZ());
         this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2, 0.0));
      }
   }

   protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_FOOD_LEVEL, 20);
      builder.define(DATA_SATURATION_LEVEL, 5.0F);
      builder.define(DATA_IS_EATING, false);
      builder.define(DATA_IS_QUEEN, false);
      builder.define(DATA_TRIBE_NAME, "");
      builder.define(DATA_IS_REBEL, false);
      builder.define(DATA_IS_PURGING, false);
      builder.define(DATA_IS_IN_POWER_STRUGGLE, false);
      builder.define(DATA_IS_SURVIVOR_QUEEN, false);
      builder.define(DATA_PROFESSION, AbstractTribalEntity.KoboldProfession.NONE.name());
      builder.define(DATA_OWNER_UUID, "");
      builder.define(DATA_COMMAND_STANCE, AbstractTribalEntity.CommandStance.WORK.name());
      builder.define(DATA_CUSTOM_GIVEN_NAME, "");
      builder.define(DATA_PROFESSION_TIER, 1);
      builder.define(DATA_PROFESSION_XP, 0);
      builder.define(DATA_WEAPON_SPECIALTY, 0);
      builder.define(DATA_PROSPERITY, 0);
      builder.define(DATA_VILLAGE_TIER, 1);
      builder.define(DATA_IS_REINCARNATING, false);
      builder.define(DATA_IS_DOWNED_QUEEN, false);
      builder.define(DATA_IS_MARKED_FOR_EXECUTION, false);
      builder.define(DATA_TRIBE_VARIANT, 0);
      builder.define(DATA_IS_SPECTATING_DUEL, false);
      builder.define(DATA_HAS_EXPEDITION_REWARD, false);
   }

   public static String generateRandomTribeName(RandomSource random) {
      boolean feminine = random.nextBoolean();
      String root = feminine
         ? FEMININE_TRIBE_ROOTS[random.nextInt(FEMININE_TRIBE_ROOTS.length)]
         : MASCULINE_TRIBE_ROOTS[random.nextInt(MASCULINE_TRIBE_ROOTS.length)];
      boolean usePrepositional = random.nextBoolean();
      String complement;
      if (usePrepositional) {
         complement = COMMON_TRIBE_DESCRIPTORS[random.nextInt(COMMON_TRIBE_DESCRIPTORS.length)];
      } else {
         complement = feminine
            ? FEMININE_TRIBE_ADJECTIVES[random.nextInt(FEMININE_TRIBE_ADJECTIVES.length)]
            : MASCULINE_TRIBE_ADJECTIVES[random.nextInt(MASCULINE_TRIBE_ADJECTIVES.length)];
      }

      return root + " " + complement;
   }

   public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
      if (spawnData instanceof AbstractTribalEntity.KoboldGroupData groupData) {
         this.setQueen(groupData.isQueenAssigned);
         if (groupData.tribeName != null && !groupData.tribeName.isEmpty()) {
            this.setTribeName(groupData.tribeName);
         }

         this.setTribeVariant(groupData.tribeVariant);
         if (this.isQueen()) {
            this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
            this.inventory.clearContent();
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         } else if (this.getProfession() == AbstractTribalEntity.KoboldProfession.NONE) {
            this.setProfession(AbstractTribalEntity.KoboldProfession.getRandomProfession(level.getRandom()));
            this.initProfessionEquipment();
         }

         this.initStartingFood();
         return super.finalizeSpawn(level, difficulty, reason, spawnData);
      } else if (reason != EntitySpawnReason.SPAWN_ITEM_USE && reason != EntitySpawnReason.DISPENSER) {
         if ((reason == EntitySpawnReason.STRUCTURE || reason == EntitySpawnReason.CHUNK_GENERATION || reason == EntitySpawnReason.NATURAL)
            && level instanceof ServerLevel serverLevel) {
            TagKey<Structure> villageTag = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("newcolleaguemod", "kobold_villages"));
            StructureStart structureStart = serverLevel.structureManager().getStructureWithPieceAt(this.blockPosition(), villageTag);
            if (structureStart != null && structureStart.isValid()) {
               String villageId = structureStart.getChunkPos().x() + "_" + structureStart.getChunkPos().z();
               KoboldVillageDataTracker.VillageData vData = KoboldVillageDataTracker.get().getOrCreateVillage(villageId, structureStart, serverLevel);
               this.setQueen(false);
               this.setTribeName(vData.tribeName);
               this.setTribeVariant(vData.tribeVariant);
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.NONE) {
                  this.setProfession(AbstractTribalEntity.KoboldProfession.getRandomProfession(level.getRandom()));
                  this.initProfessionEquipment();
               }

               this.initStartingFood();
               return super.finalizeSpawn(level, difficulty, reason, spawnData);
            }
         }

         if (this.isQueen() && this.getTribeName().isEmpty()) {
            this.setTribeName(generateRandomTribeName(level.getRandom()));
            this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
            this.setTribeVariant(KoboldTribeVariant.fromBiome(level.getBiome(this.blockPosition())).getId());
         } else if (!this.isQueen() && this.getProfession() == AbstractTribalEntity.KoboldProfession.NONE) {
            this.setProfession(AbstractTribalEntity.KoboldProfession.getRandomProfession(level.getRandom()));
            this.initProfessionEquipment();
            if (this.getTribeVariant() == 0) {
               this.setTribeVariant(KoboldTribeVariant.fromBiome(level.getBiome(this.blockPosition())).getId());
            }
         }

         if (this.isAnyQueen()) {
            this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
            this.inventory.clearContent();
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         }

         this.initStartingFood();
         return super.finalizeSpawn(level, difficulty, reason, spawnData);
      } else {
         this.setQueen(true);
         this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
         String tribe = generateRandomTribeName(level.getRandom());
         this.setTribeName(tribe);
         int variant = KoboldTribeVariant.fromBiome(level.getBiome(this.blockPosition())).getId();
         this.setTribeVariant(variant);
         AbstractTribalEntity.KoboldGroupData queenGroupData = new AbstractTribalEntity.KoboldGroupData(true, tribe, variant);
         AbstractTribalEntity.KoboldGroupData subditaGroupData = new AbstractTribalEntity.KoboldGroupData(false, tribe, variant);
         AbstractTribalEntity.KoboldProfession[] baseRoles = new AbstractTribalEntity.KoboldProfession[]{
            AbstractTribalEntity.KoboldProfession.BUILDER,
            AbstractTribalEntity.KoboldProfession.CARPENTER,
            AbstractTribalEntity.KoboldProfession.MINER,
            AbstractTribalEntity.KoboldProfession.FARMER,
            AbstractTribalEntity.KoboldProfession.HUNTER,
            AbstractTribalEntity.KoboldProfession.GUARD,
            AbstractTribalEntity.KoboldProfession.VIGILANT,
            AbstractTribalEntity.KoboldProfession.SCOUT,
            AbstractTribalEntity.KoboldProfession.ALCHEMIST
         };
         int groupSize = baseRoles.length + 1 + level.getRandom().nextInt(4);

         for (int i = 1; i < groupSize; i++) {
            AbstractTribalEntity subdita = this.createSubdita(level);
            subdita.setQueen(false);
            subdita.setTribeName(tribe);
            subdita.setTribeVariant(variant);
            AbstractTribalEntity.KoboldProfession prof = i - 1 < baseRoles.length
               ? baseRoles[i - 1]
               : AbstractTribalEntity.KoboldProfession.getRandomProfession(level.getRandom());
            subdita.setProfession(prof);
            double angle = (Math.PI * 2) * i / (groupSize - 1);
            double distance = 1.0 + level.getRandom().nextDouble() * 1.5;
            double targetX = this.getX() + Math.cos(angle) * distance;
            double targetZ = this.getZ() + Math.sin(angle) * distance;
            double targetY = this.getY();
            BlockPos basePos = BlockPos.containing(targetX, targetY, targetZ);
            BlockPos safePos = null;

            for (int dy = 0; dy <= 2; dy++) {
               int[] basePosx;
               int var28 = (basePosx = new int[]{1, -1}).length;

               for (int targetYx = 0; targetYx < var28; targetYx++) {
                  int sign = basePosx[targetYx];
                  BlockPos checkPos = basePos.above(dy * sign);
                  if (!com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos))
                     && !com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos.above()))
                     && (com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos.below())) || level.getFluidState(checkPos).is(FluidTags.WATER))) {
                     safePos = checkPos;
                     break;
                  }
               }

               if (safePos != null) {
                  break;
               }
            }

            if (safePos != null) {
               targetX = safePos.getX() + 0.5;
               targetY = safePos.getY();
               targetZ = safePos.getZ() + 0.5;
            } else {
               targetX = this.getX() + (level.getRandom().nextDouble() - 0.5) * 0.5;
               targetY = this.getY();
               targetZ = this.getZ() + (level.getRandom().nextDouble() - 0.5) * 0.5;
            }

            subdita.setPos(targetX, targetY, targetZ);
            float rot = level.getRandom().nextFloat() * 360.0F;
            subdita.setYRot(rot);
            subdita.setYHeadRot(rot);
            subdita.finalizeSpawn(level, difficulty, EntitySpawnReason.MOB_SUMMONED, subditaGroupData);
            subdita.initProfessionEquipment();
            level.addFreshEntity(subdita);
         }

         if (this.isAnyQueen()) {
            this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
            this.inventory.clearContent();
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         }

         this.initStartingFood();
         return super.finalizeSpawn(level, difficulty, reason, queenGroupData);
      }
   }

   public void initStartingFood() {
      int cookedBeefCount = 0;
      int breadCount = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(Items.COOKED_BEEF)) {
            cookedBeefCount += stack.getCount();
         } else if (stack.is(Items.BREAD)) {
            breadCount += stack.getCount();
         }
      }

      if (cookedBeefCount < 20) {
         this.inventory.addItem(new ItemStack(Items.COOKED_BEEF, 20 - cookedBeefCount));
      }

      if (breadCount < 20) {
         this.inventory.addItem(new ItemStack(Items.BREAD, 20 - breadCount));
      }
   }

   public void initProfessionEquipment() {
      if (!this.isMagicUser()) {
         boolean hasWorkGear = false;

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isWeaponOrToolOrShield(stack)
               || stack.is(Items.GLASS_BOTTLE)
               || stack.is(Items.WHEAT_SEEDS)
               || stack.is(Items.OAK_SAPLING)
               || stack.is(Items.COMPASS)) {
               hasWorkGear = true;
               break;
            }
         }

         if (!hasWorkGear) {
            switch (this.getProfession()) {
               case FARMER:
                  this.inventory.addItem(new ItemStack(Items.STONE_HOE));
                  this.inventory.addItem(new ItemStack(Items.WHEAT_SEEDS, 8));
                  break;
               case GUARD:
                  this.inventory.addItem(new ItemStack(Items.STONE_SWORD));
                  this.inventory.addItem(new ItemStack(Items.SHIELD));
                  break;
               case VIGILANT:
                  if (this.random.nextFloat() < 0.25F) {
                     this.inventory.addItem(new ItemStack(Items.CROSSBOW));
                  } else {
                     this.inventory.addItem(new ItemStack(Items.BOW));
                  }

                  this.inventory.addItem(new ItemStack(Items.ARROW, 32));
                  break;
               case HUNTER:
                  this.inventory.addItem(new ItemStack(Items.STONE_AXE));
                  break;
               case BUILDER:
                  this.inventory.addItem(new ItemStack(Items.STONE_PICKAXE));
                  this.inventory.addItem(new ItemStack(Items.STONE_SHOVEL));
                  this.inventory.addItem(new ItemStack(Items.DIRT, 16));
                  break;
               case CARPENTER:
                  this.inventory.addItem(new ItemStack(Items.STONE_AXE));
                  this.inventory.addItem(new ItemStack(Items.OAK_SAPLING, 8));
                  break;
               case ALCHEMIST:
                  this.inventory.addItem(new ItemStack(Items.GLASS_BOTTLE, 3));
                  this.inventory.addItem(new ItemStack(Items.RED_MUSHROOM, 2));
                  this.inventory.addItem(new ItemStack(Items.BROWN_MUSHROOM, 2));
                  break;
               case SCOUT:
                  this.inventory.addItem(new ItemStack(Items.LEATHER_BOOTS));
                  this.inventory.addItem(new ItemStack(Items.COMPASS));
                  break;
               case MINER:
                  this.inventory.addItem(new ItemStack(Items.STONE_PICKAXE));
                  this.inventory.addItem(new ItemStack(Items.STONE_SHOVEL));
                  this.inventory.addItem(new ItemStack(Items.TORCH, 8));
                  break;
               case SORCERESS:
                  this.inventory.addItem(new ItemStack(Items.BLAZE_ROD));
                  this.inventory.addItem(new ItemStack(Items.AMETHYST_SHARD, 4));
                  this.inventory.addItem(new ItemStack(Items.GLOWSTONE_DUST, 4));
            }
         }
      }

      this.initStartingFood();
   }

   public AbstractTribalEntity.KoboldProfession getProfession() {
      return AbstractTribalEntity.KoboldProfession.fromString((String)this.entityData.get(DATA_PROFESSION));
   }

   public void setProfession(AbstractTribalEntity.KoboldProfession profession) {
      this.entityData.set(DATA_PROFESSION, profession != null ? profession.name() : AbstractTribalEntity.KoboldProfession.NONE.name());
      this.updateRulerCustomName();
   }

   public AbstractTribalEntity.CommandStance getCommandStance() {
      return AbstractTribalEntity.CommandStance.fromString((String)this.entityData.get(DATA_COMMAND_STANCE));
   }

   public void setCommandStance(AbstractTribalEntity.CommandStance stance) {
      this.entityData.set(DATA_COMMAND_STANCE, (stance != null ? stance : AbstractTribalEntity.CommandStance.WORK).name());
      if (stance == AbstractTribalEntity.CommandStance.FOLLOW || stance == AbstractTribalEntity.CommandStance.GUARD) {
         if (this.isSleeping()) {
            this.stopSleeping();
            this.sleepCooldown = 100;
         }
      }
   }

   public String getCustomGivenName() {
      return (String)this.entityData.get(DATA_CUSTOM_GIVEN_NAME);
   }

   public void setCustomGivenName(String name) {
      this.entityData.set(DATA_CUSTOM_GIVEN_NAME, name != null ? name : "");
      this.updateRulerCustomName();
   }

   public int getProfessionTier() {
      return (Integer)this.entityData.get(DATA_PROFESSION_TIER);
   }

   public void setProfessionTier(int tier) {
      this.entityData.set(DATA_PROFESSION_TIER, Math.max(1, tier));
      this.updateRulerCustomName();
   }

   public int getProfessionXP() {
      return (Integer)this.entityData.get(DATA_PROFESSION_XP);
   }

   public boolean hasPendingExpeditionReward() {
      return Boolean.TRUE.equals(this.entityData.get(DATA_HAS_EXPEDITION_REWARD));
   }

   public Component getScoutDisplayNameComponent() {
      String custom = this.getCustomGivenName();
      return (custom != null && !custom.isBlank())
              ? Component.literal(custom)
              : this.getProfession().getDisplayNameComponent();
   }

   public void setPendingExpeditionReward(List<ItemStack> items, @Nullable ScoutExpeditionTarget target, boolean hasDriedGhast) {
      this.pendingExpeditionItems.clear();
      if (items != null) {
         for (ItemStack s : items) {
            if (s != null && !s.isEmpty()) {
               this.pendingExpeditionItems.add(s.copy());
            }
         }
      }
      this.pendingExpeditionTarget = target;
      this.pendingExpeditionDriedGhast = hasDriedGhast;
      this.entityData.set(DATA_HAS_EXPEDITION_REWARD, !this.pendingExpeditionItems.isEmpty());
   }

   public void deliverPendingExpeditionRewards(ServerPlayer player) {
      if (this.pendingExpeditionItems.isEmpty()) {
         this.entityData.set(DATA_HAS_EXPEDITION_REWARD, false);
         return;
      }

      for (ItemStack stack : this.pendingExpeditionItems) {
         if (!stack.isEmpty()) {
            ItemStack copy = stack.copy();
            if (!player.getInventory().add(copy)) {
               this.spawnAtLocation((ServerLevel) player.level(), copy);
            }
         }
      }

      Component targetName = this.pendingExpeditionTarget != null
              ? this.pendingExpeditionTarget.getDisplayNameComponent().copy().withStyle(this.pendingExpeditionTarget.nameColor())
              : Component.translatable("profession.newcolleaguemod.scout");

      player.sendSystemMessage(Component.translatable(
              "message.newcolleaguemod.expedition.delivered",
              this.getScoutDisplayNameComponent().copy().withStyle(ChatFormatting.AQUA),
              targetName
      ).withStyle(ChatFormatting.GREEN));

      if (this.pendingExpeditionDriedGhast) {
         player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.dried_ghast_found")
                 .withStyle(ChatFormatting.AQUA));
      }

      this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.15F);
      this.playSound(SoundEvents.PLAYER_LEVELUP, 0.7F, 1.3F);
      if (this.level() instanceof ServerLevel sl) {
         sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2D, this.getZ(), 14, 0.35D, 0.4D, 0.35D, 0.08D);
      }

      this.pendingExpeditionItems.clear();
      this.pendingExpeditionTarget = null;
      this.pendingExpeditionDriedGhast = false;
      this.entityData.set(DATA_HAS_EXPEDITION_REWARD, false);
   }

   public void setProfessionXP(int xp) {
      this.entityData.set(DATA_PROFESSION_XP, Math.max(0, xp));
   }

   public AbstractTribalEntity.WeaponSpecialty getWeaponSpecialty() {
      int ordinal = (Integer)this.entityData.get(DATA_WEAPON_SPECIALTY);
      return AbstractTribalEntity.WeaponSpecialty.fromOrdinal(ordinal);
   }

   public void setWeaponSpecialty(AbstractTribalEntity.WeaponSpecialty specialty) {
      this.entityData.set(DATA_WEAPON_SPECIALTY, specialty != null ? specialty.ordinal() : 0);
   }

   public int getRequiredXPForTier(int tier) {
      return switch (tier) {
         case 2 -> 250;
         case 3 -> 1500;
         case 4 -> 4000;
         default -> Integer.MAX_VALUE;
      };
   }

   public String getProfessionRankTitle() {
      return getProfessionRankTitle(this.getProfession(), this.getProfessionTier());
   }

   public MutableComponent getProfessionRankTitleComponent() {
      return getProfessionRankTitleComponent(this.getProfession(), this.getProfessionTier());
   }

   public static MutableComponent getProfessionRankTitleComponent(AbstractTribalEntity.KoboldProfession prof, int tier) {
      int clampedTier = Math.max(1, Math.min(4, tier));
      if (prof == AbstractTribalEntity.KoboldProfession.GUARD) {
         return Component.translatable("profession_rank.newcolleaguemod.guard." + clampedTier);
      } else if (prof == AbstractTribalEntity.KoboldProfession.VIGILANT) {
         return Component.translatable("profession_rank.newcolleaguemod.vigilant." + clampedTier);
      } else if (prof == AbstractTribalEntity.KoboldProfession.BUILDER) {
         return Component.translatable("profession_rank.newcolleaguemod.builder." + clampedTier);
      } else if (prof == AbstractTribalEntity.KoboldProfession.ALCHEMIST) {
         return Component.translatable("profession_rank.newcolleaguemod.alchemist." + clampedTier);
      } else if (prof == AbstractTribalEntity.KoboldProfession.SORCERESS) {
         return Component.translatable("profession_rank.newcolleaguemod.sorceress." + clampedTier);
      } else {
         return Component.translatable("profession_rank.newcolleaguemod.generic." + clampedTier, prof.getDisplayNameComponent());
      }
   }

   public static String getProfessionRankTitle(AbstractTribalEntity.KoboldProfession prof, int tier) {
      if (prof == AbstractTribalEntity.KoboldProfession.GUARD) {
         return switch (tier) {
            case 2 -> "Guardia Oficial";
            case 3 -> "Guardia Veterana";
            case 4 -> "Guardia de Élite";
            default -> "Guardia Recluta";
         };
      } else if (prof == AbstractTribalEntity.KoboldProfession.VIGILANT) {
         return switch (tier) {
            case 2 -> "Vigilante Oficial";
            case 3 -> "Vigilante Veterana";
            case 4 -> "Vigilante de Élite";
            default -> "Vigilante Recluta";
         };
      } else if (prof == AbstractTribalEntity.KoboldProfession.BUILDER) {
         return switch (tier) {
            case 2 -> "Constructora Aprendiz";
            case 3 -> "Constructora Veterana";
            case 4 -> "Arquitecta Maestra";
            default -> "Constructora Novata";
         };
      } else if (prof == AbstractTribalEntity.KoboldProfession.ALCHEMIST) {
         return switch (tier) {
            case 2 -> "Boticaria Tribal";
            case 3 -> "Alquimista Veterana";
            case 4 -> "Gran Maestra Alquimista";
            default -> "Alquimista Novata";
         };
      } else if (prof == AbstractTribalEntity.KoboldProfession.SORCERESS) {
         return switch (tier) {
            case 2 -> "Maga";
            case 3 -> "Bruja";
            case 4 -> "Hechicera";
            default -> "Novicia";
         };
      } else {
         String base = prof.getDisplayName();

         return switch (tier) {
            case 2 -> base + " Aprendiz";
            case 3 -> base + " Veterana";
            case 4 -> base + " Maestra";
            default -> base + " Novata";
         };
      }
   }

   public void addProfessionXP(int amount) {
      if (amount > 0 && !this.level().isClientSide()) {
         if (this.isOwned()) {
            if (!this.isAnyQueen() && this.getProfession() != AbstractTribalEntity.KoboldProfession.NONE) {
               int currentTier = this.getProfessionTier();
               if (currentTier < 4) {
                  int currentXP = this.getProfessionXP();
                  int newXP = currentXP + amount;
                  this.setProfessionXP(newXP);
                  int nextTier = currentTier + 1;
                  int requiredXP = this.getRequiredXPForTier(nextTier);
                  if (newXP >= requiredXP) {
                     int villageLevel = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
                     if (villageLevel >= nextTier) {
                        this.promoteProfessionTier(nextTier);
                     }
                  }
               }
            }
         }
      }
   }

   public void promoteProfessionTier(int nextTier) {
      if (nextTier > this.getProfessionTier() && nextTier <= 4) {
         if (this.isOwned()) {
            this.setProfessionTier(nextTier);
            this.upgradeToolsOnPromotion(nextTier);
            if (this.level() instanceof ServerLevel serverLevel) {
               serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.5, 0.4, 0.08);
               serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
               this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
               this.triggerActionAnimation();
               MutableComponent nameComp = !this.getCustomGivenName().isEmpty()
                  ? Component.literal(this.getCustomGivenName())
                  : this.getProfession().getDisplayNameComponent();
               MutableComponent rankTitleComp = this.getProfessionRankTitleComponent();
               Component msg = Component.translatable("message.newcolleaguemod.profession.promoted", nameComp, rankTitleComp).withStyle(ChatFormatting.GOLD);
               ServerPlayer owner = this.getOwner() instanceof ServerPlayer sp ? sp : null;
               if (owner != null) {
                  owner.sendSystemMessage(msg);
               } else {
                  for (ServerPlayer player : serverLevel.players()) {
                     if (player.distanceToSqr(this) < 2500.0) {
                        player.sendSystemMessage(msg);
                     }
                  }
               }
            }
         }
      }
   }

   public void upgradeToolsOnPromotion(int nextTier) {
      if (!this.level().isClientSide()) {
         AbstractTribalEntity.KoboldProfession prof = this.getProfession();
         if (prof == AbstractTribalEntity.KoboldProfession.MINER) {
            if (nextTier == 3) {
               if (this.getBestPickaxeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_PICKAXE));
                  this.equipPickaxe();
               }
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.DIAMOND_PICKAXE));
               this.equipPickaxe();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.CARPENTER) {
            if (nextTier == 3) {
               if (this.getBestAxeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_AXE));
                  this.equipAxe();
               }
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.DIAMOND_AXE));
               this.equipAxe();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.FARMER) {
            if (nextTier == 3) {
               if (this.getBestHoeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_HOE));
                  this.equipHoe();
               }
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.DIAMOND_HOE));
               this.equipHoe();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.HUNTER) {
            if (nextTier == 3) {
               if (this.getBestAxeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_AXE));
               }

               if (!this.hasRangedWeapon()) {
                  this.inventory.addItem(new ItemStack(Items.BOW));
               }

               this.inventory.addItem(new ItemStack(Items.ARROW, 32));
               this.autoEquipForWorkOrDefense();
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.DIAMOND_AXE));
               this.inventory.addItem(new ItemStack(Items.CROSSBOW));
               this.inventory.addItem(new ItemStack(Items.ARROW, 64));
               this.autoEquipForWorkOrDefense();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.GUARD) {
            AbstractTribalEntity.WeaponSpecialty spec = this.getWeaponSpecialty();
            if (nextTier == 3) {
               ItemStack weaponReward = switch (spec) {
                  case AXE -> new ItemStack(Items.IRON_AXE);
                  case SPEAR, TRIDENT -> new ItemStack(Items.TRIDENT);
                  case MACE -> new ItemStack(Items.MACE);
                  default -> new ItemStack(Items.IRON_SWORD);
               };
               this.inventory.addItem(weaponReward);
               if (!this.hasShieldInInventory() && !isShield(this.getOffhandItem())) {
                  this.inventory.addItem(new ItemStack(Items.SHIELD));
               }

               this.equipStandardGuardEquipment();
               this.autoEquipWeaponsAndShield();
            } else if (nextTier == 4) {
               ItemStack weaponReward = switch (spec) {
                  case AXE -> new ItemStack(Items.DIAMOND_AXE);
                  case SPEAR, TRIDENT -> new ItemStack(Items.TRIDENT);
                  case MACE -> new ItemStack(Items.MACE);
                  default -> new ItemStack(Items.DIAMOND_SWORD);
               };
               this.inventory.addItem(weaponReward);
               this.inventory.addItem(new ItemStack(Items.SHIELD));
               this.equipEliteGuardEquipment(true);
               this.autoEquipWeaponsAndShield();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.VIGILANT) {
            if (nextTier == 3) {
               this.inventory.addItem(new ItemStack(Items.BOW));
               this.inventory.addItem(new ItemStack(Items.CROSSBOW));
               this.inventory.addItem(new ItemStack(Items.ARROW, 64));
               if (getItemEquipmentTier(this.getMainHandItem()) < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_SWORD));
               }

               this.equipStandardGuardEquipment();
               this.autoEquipWeaponsAndShield();
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.CROSSBOW));
               this.inventory.addItem(new ItemStack(Items.BOW));
               this.inventory.addItem(new ItemStack(Items.ARROW, 64));
               this.inventory.addItem(new ItemStack(Items.ARROW, 64));
               this.inventory.addItem(new ItemStack(Items.DIAMOND_SWORD));
               this.equipEliteGuardEquipment(true);
               this.autoEquipWeaponsAndShield();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.BUILDER) {
            if (nextTier == 3) {
               if (this.getBestPickaxeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_PICKAXE));
               }

               if (this.getBestShovelTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_SHOVEL));
               }

               if (this.getBestAxeTier() < 2) {
                  this.inventory.addItem(new ItemStack(Items.IRON_AXE));
               }

               this.equipPickaxe();
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.DIAMOND_PICKAXE));
               this.inventory.addItem(new ItemStack(Items.DIAMOND_SHOVEL));
               this.inventory.addItem(new ItemStack(Items.DIAMOND_AXE));
               this.equipPickaxe();
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.ALCHEMIST) {
            if (nextTier == 2) {
               this.inventory.addItem(new ItemStack(Items.GLASS_BOTTLE, 3));
               this.inventory.addItem(new ItemStack(Items.GOLD_NUGGET, 4));
               this.inventory.addItem(new ItemStack(Items.CARROT, 4));
            } else if (nextTier == 3) {
               this.inventory.addItem(new ItemStack(Items.GLASS_BOTTLE, 6));
               this.inventory.addItem(new ItemStack(Items.NETHER_WART, 4));
               this.inventory.addItem(new ItemStack(Items.BLAZE_POWDER, 2));
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.GOLDEN_APPLE, 1));
               this.inventory.addItem(new ItemStack(Items.GHAST_TEAR, 2));
               this.inventory.addItem(new ItemStack(Items.BLAZE_POWDER, 4));
               this.inventory.addItem(new ItemStack(Items.GLASS_BOTTLE, 8));
            }
         } else if (prof == AbstractTribalEntity.KoboldProfession.SORCERESS) {
            if (nextTier == 2) {
               this.inventory.addItem(new ItemStack(Items.AMETHYST_SHARD, 4));
               this.inventory.addItem(new ItemStack(Items.BLAZE_ROD, 1));
               this.inventory.addItem(new ItemStack(Items.GLOWSTONE_DUST, 4));
            } else if (nextTier == 3) {
               this.inventory.addItem(new ItemStack(Items.ENDER_PEARL, 2));
               this.inventory.addItem(new ItemStack(Items.NETHER_WART, 4));
               this.inventory.addItem(new ItemStack(Items.EXPERIENCE_BOTTLE, 4));
               this.inventory.addItem(new ItemStack(Items.AMETHYST_SHARD, 8));
            } else if (nextTier == 4) {
               this.inventory.addItem(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
               this.inventory.addItem(new ItemStack(Items.AMETHYST_BLOCK, 1));
               this.inventory.addItem(new ItemStack(Items.DIAMOND, 1));
               this.inventory.addItem(new ItemStack(Items.ENDER_EYE, 1));
            }
         }
      }
   }

   public boolean equipPickaxe() {
      if (this.isMagicUser()) {
         return false;
      }

      if (this.getMainHandItem().is(ItemTags.PICKAXES)) {
         return true;
      }

      int bestIndex = -1;
      int bestTier = -1;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.PICKAXES)) {
            int t = getItemEquipmentTier(stack);
            if (t > bestTier) {
               bestTier = t;
               bestIndex = i;
            }
         }
      }

      if (bestIndex != -1) {
         ItemStack old = this.getMainHandItem();
         ItemStack pick = this.inventory.removeItem(bestIndex, 1);
         this.setItemSlot(EquipmentSlot.MAINHAND, pick);
         if (!old.isEmpty()) {
            this.inventory.addItem(old);
         }

         this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         return true;
      } else {
         return false;
      }
   }

   public boolean equipShovel() {
      if (this.isMagicUser()) {
         return false;
      }

      if (this.getMainHandItem().is(ItemTags.SHOVELS)) {
         return true;
      }

      int bestIndex = -1;
      int bestTier = -1;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.SHOVELS)) {
            int t = getItemEquipmentTier(stack);
            if (t > bestTier) {
               bestTier = t;
               bestIndex = i;
            }
         }
      }

      if (bestIndex != -1) {
         ItemStack old = this.getMainHandItem();
         ItemStack shovel = this.inventory.removeItem(bestIndex, 1);
         this.setItemSlot(EquipmentSlot.MAINHAND, shovel);
         if (!old.isEmpty()) {
            this.inventory.addItem(old);
         }

         this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         return true;
      } else {
         return false;
      }
   }

   public boolean equipAxe() {
      if (this.isMagicUser()) {
         return false;
      }

      if (this.getMainHandItem().is(ItemTags.AXES)) {
         return true;
      }

      int bestIndex = -1;
      int bestTier = -1;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.AXES)) {
            int t = getItemEquipmentTier(stack);
            if (t > bestTier) {
               bestTier = t;
               bestIndex = i;
            }
         }
      }

      if (bestIndex != -1) {
         ItemStack old = this.getMainHandItem();
         ItemStack axe = this.inventory.removeItem(bestIndex, 1);
         this.setItemSlot(EquipmentSlot.MAINHAND, axe);
         if (!old.isEmpty()) {
            this.inventory.addItem(old);
         }

         this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         return true;
      } else {
         return false;
      }
   }

   public boolean equipHoe() {
      this.equipHoeForHarvesting();
      return isHoe(this.getMainHandItem());
   }

   public void equipBuilderToolFor(@Nullable BlockState targetState) {
      if (!this.isMagicUser()) {
         if (targetState == null) {
            this.ensureBuilderHasTool(ItemTags.PICKAXES);
         } else {
            if (targetState.is(BlockTags.MINEABLE_WITH_AXE)
               || targetState.is(BlockTags.LOGS)
               || targetState.is(BlockTags.PLANKS)
               || targetState.is(BlockTags.WOODEN_FENCES)
               || targetState.is(BlockTags.WOODEN_DOORS)
               || targetState.is(BlockTags.WOODEN_TRAPDOORS)
               || targetState.is(BlockTags.WOODEN_STAIRS)
               || targetState.is(BlockTags.WOODEN_SLABS)
               || targetState.is(BlockTags.WOODEN_PRESSURE_PLATES)
               || targetState.is(BlockTags.WOODEN_BUTTONS)
               || targetState.is(BlockTags.FENCE_GATES)
               || targetState.is(Blocks.CRAFTING_TABLE)
               || targetState.is(Blocks.CHEST)
               || targetState.is(Blocks.BARREL)
               || targetState.is(Blocks.BOOKSHELF)
               || targetState.is(Blocks.LECTERN)) {
               this.ensureBuilderHasTool(ItemTags.AXES);
            } else if (targetState.is(BlockTags.MINEABLE_WITH_SHOVEL)
               || targetState.is(BlockTags.DIRT)
               || targetState.is(BlockTags.SAND)
               || targetState.is(Blocks.GRAVEL)
               || targetState.is(Blocks.DIRT_PATH)
               || targetState.is(Blocks.MUD)
               || targetState.is(Blocks.CLAY)
               || targetState.is(Blocks.SOUL_SAND)
               || targetState.is(Blocks.SOUL_SOIL)) {
               this.ensureBuilderHasTool(ItemTags.SHOVELS);
            } else if (!targetState.is(BlockTags.MINEABLE_WITH_HOE)
               && !targetState.is(BlockTags.CROPS)
               && !targetState.is(Blocks.FARMLAND)
               && !targetState.is(BlockTags.LEAVES)
               && !targetState.is(Blocks.HAY_BLOCK)
               && !targetState.is(Blocks.TARGET)) {
               this.ensureBuilderHasTool(ItemTags.PICKAXES);
            } else {
               this.ensureBuilderHasTool(ItemTags.HOES);
            }
         }
      }
   }

   public void ensureBuilderHasTool(TagKey<Item> toolTag) {
      if (toolTag == ItemTags.AXES) {
         if (!this.equipAxe()) {
            int tier = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
            Item fallback = tier >= 4 ? Items.DIAMOND_AXE : (tier >= 3 ? Items.IRON_AXE : Items.STONE_AXE);
            this.forceEquipWorkTool(fallback);
         }
      } else if (toolTag == ItemTags.SHOVELS) {
         if (!this.equipShovel()) {
            int tier = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
            Item fallback = tier >= 4 ? Items.DIAMOND_SHOVEL : (tier >= 3 ? Items.IRON_SHOVEL : Items.STONE_SHOVEL);
            this.forceEquipWorkTool(fallback);
         }
      } else if (toolTag == ItemTags.HOES) {
         if (!this.equipHoe()) {
            int tier = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
            Item fallback = tier >= 4 ? Items.DIAMOND_HOE : (tier >= 3 ? Items.IRON_HOE : Items.STONE_HOE);
            this.forceEquipWorkTool(fallback);
         }
      } else if (!this.equipPickaxe()) {
         int tier = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
         Item fallback = tier >= 4 ? Items.DIAMOND_PICKAXE : (tier >= 3 ? Items.IRON_PICKAXE : Items.STONE_PICKAXE);
         this.forceEquipWorkTool(fallback);
      }
   }

   public void forceEquipWorkTool(Item toolItem) {
      ItemStack current = this.getMainHandItem();
      if (current.isEmpty() || !current.is(toolItem)) {
         ItemStack newTool = new ItemStack(toolItem);
         this.setItemSlot(EquipmentSlot.MAINHAND, newTool);
         if (!current.isEmpty()) {
            ItemStack leftover = this.inventory.addItem(current);
            if (!leftover.isEmpty() && this.level() instanceof ServerLevel sl) {
               this.spawnAtLocation(sl, leftover);
            }
         }

         this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
      }
   }

   public int getBestPickaxeTier() {
      int best = -1;
      if (this.getMainHandItem().is(ItemTags.PICKAXES)) {
         best = getItemEquipmentTier(this.getMainHandItem());
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack s = this.inventory.getItem(i);
         if (s.is(ItemTags.PICKAXES)) {
            best = Math.max(best, getItemEquipmentTier(s));
         }
      }

      return best;
   }

   public int getBestAxeTier() {
      int best = -1;
      if (this.getMainHandItem().is(ItemTags.AXES)) {
         best = getItemEquipmentTier(this.getMainHandItem());
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack s = this.inventory.getItem(i);
         if (s.is(ItemTags.AXES)) {
            best = Math.max(best, getItemEquipmentTier(s));
         }
      }

      return best;
   }

   public int getBestHoeTier() {
      int best = -1;
      if (isHoe(this.getMainHandItem())) {
         best = getItemEquipmentTier(this.getMainHandItem());
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack s = this.inventory.getItem(i);
         if (isHoe(s)) {
            best = Math.max(best, getItemEquipmentTier(s));
         }
      }

      return best;
   }

   public int getBestShovelTier() {
      int best = -1;
      if (this.getMainHandItem().is(ItemTags.SHOVELS)) {
         best = getItemEquipmentTier(this.getMainHandItem());
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack s = this.inventory.getItem(i);
         if (s.is(ItemTags.SHOVELS)) {
            best = Math.max(best, getItemEquipmentTier(s));
         }
      }

      return best;
   }

   public int getProsperity() {
      return (Integer)this.entityData.get(DATA_PROSPERITY);
   }

   public void setProsperity(int prosperity) {
      this.entityData.set(DATA_PROSPERITY, Math.max(0, prosperity));
   }

   public void addProsperity(int amount) {
      this.setProsperity(this.getProsperity() + amount);
   }

   public void addTribeProsperity(int amount) {
      if (amount > 0 && !this.level().isClientSide()) {
         if (this.isOwned()) {
            if (this.isAnyQueen()) {
               this.addProsperity(amount);
            } else {
               AbstractTribalEntity queen = this.getTribeQueen();
               if (queen != null) {
                  queen.addProsperity(amount);
               }
            }
         }
      }
   }

   public static MutableComponent getProsperityTributeRatingComponent(int prosperity) {
      if (prosperity >= 1000) {
         return Component.translatable("tribute_rating.newcolleaguemod.5");
      } else if (prosperity >= 750) {
         return Component.translatable("tribute_rating.newcolleaguemod.4");
      } else if (prosperity >= 500) {
         return Component.translatable("tribute_rating.newcolleaguemod.3");
      } else if (prosperity >= 200) {
         return Component.translatable("tribute_rating.newcolleaguemod.2");
      } else {
         return prosperity >= 100
            ? Component.translatable("tribute_rating.newcolleaguemod.1")
            : Component.translatable("tribute_rating.newcolleaguemod.insufficient", 100 - prosperity);
      }
   }

   public static String getProsperityTributeRatingName(int prosperity) {
      if (prosperity >= 1000) {
         return "\ud83d\udc51 Tributo Cúspide Legendario";
      } else if (prosperity >= 750) {
         return "Tributo Alto Espléndido";
      } else if (prosperity >= 500) {
         return "Tributo Medio Abundante";
      } else if (prosperity >= 200) {
         return "Tributo Bajo de Aldea";
      } else {
         return prosperity >= 100 ? "Tributo Mínimo de Subsistencia" : "Arcas insuficientes (faltan " + (100 - prosperity) + " pts para Tributo)";
      }
   }

   public VillageTier getVillageTier() {
      if (!this.isAnyQueen()) {
         AbstractTribalEntity queen = this.getTribeQueen();
         if (queen != null && queen != this) {
            return queen.getVillageTier();
         }
      }

      int tierLevel = (Integer)this.entityData.get(DATA_VILLAGE_TIER);
      if (tierLevel <= 0) {
         tierLevel = 1;
      }

      return VillageTier.fromLevel(tierLevel);
   }

   public void setVillageTier(VillageTier tier) {
      int oldTierLevel = this.getVillageTier().getLevel();
      int newTierLevel = tier != null ? tier.getLevel() : 1;
      this.entityData.set(DATA_VILLAGE_TIER, newTierLevel);
      if (newTierLevel > oldTierLevel && !this.level().isClientSide()) {
         this.updateRulerCustomName();
         this.onVillageTierUpgraded(this.getVillageTier());
      }
   }

   public void onVillageTierUpgraded(VillageTier newTier) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.2F, 1.0F);
         serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
         serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 25, 0.8, 0.8, 0.8, 0.1);
         serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
         this.updateRulerCustomName();
         MutableComponent speaker = this.getQueenSpeakerComponent();
         MutableComponent announcement = Component.translatable(
            "message.newcolleaguemod.village.tier_upgraded",
            Component.literal(newTier.getIcon() + " ").append(newTier.getDisplayNameComponent()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
            this.getQueenRankComponent().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.YELLOW);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(announcement));
         } else {
            for (ServerPlayer nearby : serverLevel.getPlayers(p -> p.distanceToSqr(this) <= 2304.0)) {
               nearby.sendSystemMessage(speaker.copy().append(announcement));
            }
         }

         this.updateEquipmentForVillageTier(newTier);
      }
   }

   public void updateEquipmentForVillageTier(VillageTier tier) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;

         for (AbstractTribalEntity member : serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && (Objects.equals(k.getTribeName(), this.getTribeName()) || k == this || k.getTribeQueen() == this)
         )) {
            member.entityData.set(DATA_VILLAGE_TIER, tier.getLevel());
            if (member.isDefender() && tier.getLevel() >= 3) {
               member.setProfessionTier(2);
            }

            member.autoEquipArmor();
            member.autoEquipForWorkOrDefense();
         }
      }
   }

   public void equipEliteGuardEquipment(boolean isDiamondFortress) {
      int variant = Math.abs(this.getUUID().hashCode()) % 4;
      switch (variant) {
         case 0:
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.CHAINMAIL_BOOTS));
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            break;
         case 1:
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(isDiamondFortress ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            break;
         case 2:
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            break;
         case 3:
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT) {
               this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            } else {
               this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
               this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            }
      }

      this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_DIAMOND.value(), 1.0F, 1.0F);
   }

   public void equipStandardGuardEquipment() {
      if (this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
         this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
      }

      if (this.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
         this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
      }

      if (this.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) {
         this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.CHAINMAIL_LEGGINGS));
      }

      if (this.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
         this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
      }

      if (this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
         this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      }
   }

   public @Nullable VillageProject getActiveVillageProject() {
      return this.activeVillageProject;
   }

   public void setActiveVillageProject(@Nullable VillageProject project) {
      this.activeVillageProject = project;
   }

   public @Nullable BlockPos getCampCenterPos() {
      if (this.campCenterPos != null) {
         return this.campCenterPos;
      } else {
         AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
         if (queen != null && queen != this && queen.campCenterPos != null) {
            this.campCenterPos = queen.campCenterPos;
            return this.campCenterPos;
         } else {
            return this.blockPosition();
         }
      }
   }

   public void setCampCenterPos(@Nullable BlockPos pos) {
      this.campCenterPos = pos;
   }

   public @Nullable BlockPos findNonOverlappingSite(NbtStructureLoader.StructureType type) {
      KoboldTribeVariant variant = KoboldTribeVariant.byId(this.getTribeVariant());
      Vec3i dims = NbtStructureLoader.getDimensions(this.level(), type, variant);
      int width = dims.getX();
      int length = dims.getZ();
      if (type != NbtStructureLoader.StructureType.CAMPFIRE_BASE) {
         BlockPos site = this.findZonedSiteForStructure(type, width, length);
         return site != null ? site : this.findNonOverlappingSiteGeneral(width, length, type);
      }

      BlockPos center = this.getCampCenterPos();
      int ox = -width / 2;
      int oz = -length / 2;
      int candMinX = center.getX() + ox;
      int candMinZ = center.getZ() + oz;
      int candMaxX = candMinX + width - 1;
      int candMaxZ = candMinZ + length - 1;
      int surfaceY = this.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
      BlockPos surfacePos = new BlockPos(center.getX(), surfaceY, center.getZ());

      while (
         surfacePos.getY() > this.level().getMinY()
            && (this.level().getBlockState(surfacePos).isAir() || this.level().getBlockState(surfacePos).is(BlockTags.LEAVES))
      ) {
         surfacePos = surfacePos.below();
      }

      int targetY = Math.max(this.level().getMinY() + 1, surfacePos.getY());
      this.setCampCenterPos(new BlockPos(center.getX(), targetY, center.getZ()));
      NbtStructureLoader.VillagePlot plot = new NbtStructureLoader.VillagePlot(candMinX, candMinZ, candMaxX, candMaxZ, type);
      this.occupiedVillagePlots.add(plot);
      return new BlockPos(candMinX, targetY, candMinZ);
   }

   private @Nullable BlockPos findZonedSiteForStructure(NbtStructureLoader.StructureType type, int width, int length) {
      BlockPos center = this.getCampCenterPos();
      int baseAngle = this.getVillageOrientationAngle();
      switch (type) {
         case TENT:
            int[] vRows = new int[]{11, 18, 25, 32};
            int[] uSides = new int[]{-6, 6, -12, 12};
            int[] var57 = vRows;
            int var51 = vRows.length;

            for (int var44 = 0; var44 < var51; var44++) {
               int v = var57[var44];
               int[] var80 = uSides;
               int var76 = uSides.length;

               for (int var70 = 0; var70 < var76; var70++) {
                  int u = var80[var70];

                  for (int du = 0; du <= 2; du += 2) {
                     for (int dv = 0; dv <= 2; dv += 2) {
                        BlockPos worldPos = this.localToWorld(center, baseAngle, u + du, v + dv);
                        BlockPos res = this.testAndSelectCandidatePlot(worldPos.getX() - width / 2, worldPos.getZ() - length / 2, width, length, type);
                        if (res != null) {
                           return res;
                        }
                     }
                  }
               }
            }

            for (int dist = 10; dist <= 34; dist += 3) {
               for (int da = -40; da <= 40; da += 10) {
                  double rad = Math.toRadians((baseAngle + da + 360) % 360);
                  int cx = center.getX() + (int)Math.round(dist * Math.sin(rad));
                  int cz = center.getZ() - (int)Math.round(dist * Math.cos(rad));
                  BlockPos res = this.testAndSelectCandidatePlot(cx - width / 2, cz - length / 2, width, length, type);
                  if (res != null) {
                     return res;
                  }
               }
            }
            break;
         case FARM:
            int[] vBands = new int[]{-13, -20, -27, -34};
            int[] uPlots = new int[]{0, -7, 7, -14, 14};
            int[] var56 = vBands;
            int var49 = vBands.length;

            for (int var42 = 0; var42 < var49; var42++) {
               int v = var56[var42];
               int[] var79 = uPlots;
               int var74 = uPlots.length;

               for (int var68 = 0; var68 < var74; var68++) {
                  int u = var79[var68];

                  for (int du = 0; du <= 2; du += 2) {
                     for (int dv = 0; dv <= 2; dv += 2) {
                        BlockPos worldPos = this.localToWorld(center, baseAngle, u + du, v + dv);
                        BlockPos res = this.testAndSelectCandidatePlot(worldPos.getX() - width / 2, worldPos.getZ() - length / 2, width, length, type);
                        if (res != null) {
                           return res;
                        }
                     }
                  }
               }
            }

            for (int dist = 12; dist <= 36; dist += 3) {
               for (int da = -40; da <= 40; da += 10) {
                  double rad = Math.toRadians((baseAngle + 180 + da + 360) % 360);
                  int cx = center.getX() + (int)Math.round(dist * Math.sin(rad));
                  int cz = center.getZ() - (int)Math.round(dist * Math.cos(rad));
                  BlockPos res = this.testAndSelectCandidatePlot(cx - width / 2, cz - length / 2, width, length, type);
                  if (res != null) {
                     return res;
                  }
               }
            }
            break;
         case STOREHOUSE:
            int[] uFlanks = new int[]{11, -11, 17, -17};
            int[] vOffsets = new int[]{0, 5, -5, 10, -10};
            int[] var54 = uFlanks;
            int var47 = uFlanks.length;

            for (int var40 = 0; var40 < var47; var40++) {
               int u = var54[var40];
               int[] var78 = vOffsets;
               int var72 = vOffsets.length;

               for (int var66 = 0; var66 < var72; var66++) {
                  int v = var78[var66];

                  for (int du = 0; du <= 2; du += 2) {
                     for (int dv = 0; dv <= 2; dv += 2) {
                        BlockPos worldPos = this.localToWorld(center, baseAngle, u + du, v + dv);
                        BlockPos res = this.testAndSelectCandidatePlot(worldPos.getX() - width / 2, worldPos.getZ() - length / 2, width, length, type);
                        if (res != null) {
                           return res;
                        }
                     }
                  }
               }
            }

            for (int dist = 9; dist <= 24; dist += 3) {
               int[] var60;
               int var55 = (var60 = new int[]{90, 270}).length;

               for (int var48 = 0; var48 < var55; var48++) {
                  int side = var60[var48];

                  for (int da = -30; da <= 30; da += 10) {
                     double rad = Math.toRadians((baseAngle + side + da + 360) % 360);
                     int cx = center.getX() + (int)Math.round(dist * Math.sin(rad));
                     int cz = center.getZ() - (int)Math.round(dist * Math.cos(rad));
                     BlockPos res = this.testAndSelectCandidatePlot(cx - width / 2, cz - length / 2, width, length, type);
                     if (res != null) {
                        return res;
                     }
                  }
               }
            }
            break;
         case WATCHTOWER:
            int perimeterDist = 32;
            int[] cornerOffsets = new int[]{45, 225, 315, 135};
            int[] var11 = cornerOffsets;
            int rad = cornerOffsets.length;

            for (int side = 0; side < rad; side++) {
               int cornerDeg = var11[side];
               int cornerAngle = (baseAngle + cornerDeg) % 360;
               double radx = Math.toRadians(cornerAngle);
               int targetCenterX = center.getX() + (int)Math.round(perimeterDist * Math.sin(radx));
               int targetCenterZ = center.getZ() - (int)Math.round(perimeterDist * Math.cos(radx));
               boolean alreadyFortified = false;

               for (NbtStructureLoader.VillagePlot plot : this.occupiedVillagePlots) {
                  if (plot.structureType() == NbtStructureLoader.StructureType.WATCHTOWER && plot.centerDistanceSqr(targetCenterX, targetCenterZ) <= 196.0) {
                     alreadyFortified = true;
                     break;
                  }
               }

               if (!alreadyFortified) {
                  for (int dr = 0; dr <= 4; dr += 2) {
                     for (int da = -16; da <= 16; da += 8) {
                        double candRad = Math.toRadians((cornerAngle + da + 360) % 360);
                        int r = perimeterDist + dr;
                        int cx = center.getX() + (int)Math.round(r * Math.sin(candRad));
                        int cz = center.getZ() - (int)Math.round(r * Math.cos(candRad));
                        BlockPos res = this.testAndSelectCandidatePlot(cx - width / 2, cz - length / 2, width, length, type);
                        if (res != null) {
                           return res;
                        }
                     }
                  }
               }
            }

            int[] gateOffsets = new int[]{0, 90, 180, 270};
            int[] var58 = gateOffsets;
            int var53 = gateOffsets.length;

            for (int var46 = 0; var46 < var53; var46++) {
               int gateDeg = var58[var46];
               int gateAngle = (baseAngle + gateDeg) % 360;
               double radx = Math.toRadians(gateAngle);
               int cx = center.getX() + (int)Math.round(perimeterDist * Math.sin(radx));
               int cz = center.getZ() - (int)Math.round(perimeterDist * Math.cos(radx));
               BlockPos res = this.testAndSelectCandidatePlot(cx - width / 2, cz - length / 2, width, length, type);
               if (res != null) {
                  return res;
               }
            }
      }

      return null;
   }

   private BlockPos localToWorld(BlockPos center, int baseAngle, int u, int v) {
      double beta = Math.toRadians(baseAngle);
      int dx = (int)Math.round(u * Math.cos(beta) + v * Math.sin(beta));
      int dz = (int)Math.round(u * Math.sin(beta) - v * Math.cos(beta));
      return new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz);
   }

   private @Nullable BlockPos testAndSelectCandidatePlot(int candMinX, int candMinZ, int width, int length, NbtStructureLoader.@Nullable StructureType type) {
      BlockPos center = this.getCampCenterPos();
      int candMaxX = candMinX + width - 1;
      int candMaxZ = candMinZ + length - 1;

      for (NbtStructureLoader.VillagePlot plot : this.occupiedVillagePlots) {
         if (plot.intersects(candMinX, candMinZ, candMaxX, candMaxZ, 2)) {
            return null;
         }
      }

      if (Math.abs(candMinX + width / 2 - center.getX()) <= 4 && Math.abs(candMinZ + length / 2 - center.getZ()) <= 4) {
         return null;
      }

      int minY = Integer.MAX_VALUE;
      int maxY = Integer.MIN_VALUE;

      for (int x = candMinX; x <= candMaxX; x++) {
         int z = candMinZ;

         while (z <= candMaxZ) {
            int surfaceY = this.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos testPos = new BlockPos(x, surfaceY, z);

            while (
               testPos.getY() > this.level().getMinY()
                  && (this.level().getBlockState(testPos).isAir() || this.level().getBlockState(testPos).is(BlockTags.LEAVES))
            ) {
               testPos = testPos.below();
            }

            int y = testPos.getY();
            BlockState stateAt = this.level().getBlockState(testPos);
            BlockState stateAbove = this.level().getBlockState(testPos.above());
            if (!stateAt.getFluidState().is(FluidTags.WATER)
               && !stateAt.getFluidState().is(FluidTags.LAVA)
               && !stateAbove.getFluidState().is(FluidTags.WATER)
               && !stateAbove.getFluidState().is(FluidTags.LAVA)) {
               if (!stateAt.hasBlockEntity()
                  && !stateAbove.hasBlockEntity()
                  && !stateAt.is(Blocks.CHEST)
                  && !stateAt.is(Blocks.BARREL)
                  && !(stateAt.getBlock() instanceof BedBlock)) {
                  if (y < minY) {
                     minY = y;
                  }

                  if (y > maxY) {
                     maxY = y;
                  }

                  z++;
                  continue;
               }

               return null;
            }

            return null;
         }
      }

      if (maxY - minY > 3) {
         return null;
      }

      int chosenY = (minY + maxY) / 2;
      NbtStructureLoader.VillagePlot chosenPlot = new NbtStructureLoader.VillagePlot(candMinX, candMinZ, candMaxX, candMaxZ, type);
      this.occupiedVillagePlots.add(chosenPlot);
      return new BlockPos(candMinX, chosenY, candMinZ);
   }

   public @Nullable BlockPos findNonOverlappingSiteGeneral(int width, int length, NbtStructureLoader.@Nullable StructureType type) {
      BlockPos center = this.getCampCenterPos();
      if (this.occupiedVillagePlots.isEmpty()) {
         this.occupiedVillagePlots
            .add(
               new NbtStructureLoader.VillagePlot(
                  center.getX() - 3, center.getZ() - 3, center.getX() + 3, center.getZ() + 3, NbtStructureLoader.StructureType.CAMPFIRE_BASE
               )
            );
      }

      for (int dist = 8; dist <= 44; dist += 3) {
         for (int angleDeg = 0; angleDeg < 360; angleDeg += 20) {
            double rad = Math.toRadians(angleDeg);
            int ox = (int)Math.round(dist * Math.sin(rad));
            int oz = -((int)Math.round(dist * Math.cos(rad)));
            int candMinX = center.getX() + ox;
            int candMinZ = center.getZ() + oz;
            BlockPos res = this.testAndSelectCandidatePlot(candMinX, candMinZ, width, length, type);
            if (res != null) {
               return res;
            }
         }
      }

      return null;
   }

   public @Nullable BlockPos findNonOverlappingSite(int width, int length) {
      return this.findNonOverlappingSiteGeneral(width, length, null);
   }

   public boolean startCustomVillageProject(Identifier templateId, String displayName) {
      if (this.activeVillageProject != null && !this.activeVillageProject.isCompleted()) {
         return false;
      }

      Vec3i dims = NbtStructureLoader.getDimensions(this.level(), templateId).orElse(new Vec3i(5, 5, 5));
      BlockPos origin = this.findNonOverlappingSite(dims.getX(), dims.getZ());
      if (origin == null) {
         Component speaker = this.getQueenSpeakerComponent();
         Component msg = Component.translatable(
            "message.newcolleaguemod.build.no_space",
            Component.literal(displayName).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.RED);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(msg));
         }

         return false;
      } else {
         this.villageProjectMissingItem = null;
         this.activeVillageProject = new VillageProject(templateId, displayName, origin, this.level());
         Level msg;
         if ((msg = this.level()) instanceof ServerLevel) {
            ServerLevel sl = (ServerLevel)msg;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0F, 0.9F);
            sl.sendParticles(
               ParticleTypes.HAPPY_VILLAGER, origin.getX() + dims.getX() / 2.0, origin.getY() + 1.0, origin.getZ() + dims.getZ() / 2.0, 16, 1.5, 0.5, 1.5, 0.05
            );
         }

         Component speaker = this.getQueenSpeakerComponent();
         Component msgx = Component.translatable(
            "message.newcolleaguemod.build.custom_started",
            Component.literal(displayName).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.YELLOW);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(msgx));
         }

         return true;
      }
   }

   public boolean startNewVillageProject(NbtStructureLoader.StructureType type) {
      return this.startNewVillageProject(type, null, Rotation.NONE);
   }

   public boolean startNewVillageProject(NbtStructureLoader.StructureType type, @Nullable BlockPos customOrigin) {
      return this.startNewVillageProject(type, customOrigin, Rotation.NONE);
   }

   public boolean startNewVillageProject(NbtStructureLoader.StructureType type, @Nullable BlockPos customOrigin, @Nullable Rotation rotation) {
      return this.startNewVillageProject(type, customOrigin, rotation, KoboldTribeVariant.byId(this.getTribeVariant()));
   }

   public boolean startNewVillageProject(
      NbtStructureLoader.StructureType type, @Nullable BlockPos customOrigin, @Nullable Rotation rotation, @Nullable KoboldTribeVariant customVariant
   ) {
      if (this.activeVillageProject != null && !this.activeVillageProject.isCompleted()) {
         return false;
      }

      KoboldTribeVariant variant = customVariant != null ? customVariant : KoboldTribeVariant.byId(this.getTribeVariant());
      Rotation rot = rotation != null ? rotation : Rotation.NONE;
      BlockPos origin = customOrigin != null ? customOrigin : this.findNonOverlappingSite(type);
      if (origin == null) {
         Component speaker = this.getQueenSpeakerComponent();
         Component msg = Component.translatable(
            "message.newcolleaguemod.build.no_space",
            type.getDisplayNameComponent().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.RED);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(msg));
         }

         return false;
      } else {
         Vec3i dims = NbtStructureLoader.getDimensions(this.level(), type, variant, rot);
         if (customOrigin != null) {
            this.occupiedVillagePlots
               .add(new NbtStructureLoader.VillagePlot(origin.getX(), origin.getZ(), origin.getX() + dims.getX() - 1, origin.getZ() + dims.getZ() - 1, type));
         }

         if (type == NbtStructureLoader.StructureType.CAMPFIRE_BASE && this.campCenterPos == null) {
            this.campCenterPos = origin.offset(dims.getX() / 2, 0, dims.getZ() / 2);
         }

         this.villageProjectMissingItem = null;
         this.activeVillageProject = new VillageProject(type, origin, this.level(), variant, rot);
         Level owner;
         if ((owner = this.level()) instanceof ServerLevel) {
            ServerLevel sl = (ServerLevel)owner;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0F, 0.9F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, origin.getX() + 2.5, origin.getY() + 1.0, origin.getZ() + 2.5, 16, 1.5, 0.5, 1.5, 0.05);
         }

         Component speaker = this.getQueenSpeakerComponent();

         String zoneKey = switch (type) {
            case CAMPFIRE_BASE -> "message.newcolleaguemod.build.zone.campfire";
            case TENT -> "message.newcolleaguemod.build.zone.tent";
            case FARM -> "message.newcolleaguemod.build.zone.farm";
            case STOREHOUSE -> "message.newcolleaguemod.build.zone.storehouse";
            case WATCHTOWER -> "message.newcolleaguemod.build.zone.watchtower";
         };
         Component msg = Component.translatable(
            "message.newcolleaguemod.build.started",
            type.getDisplayNameComponent().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
            Component.translatable(zoneKey)
         ).withStyle(ChatFormatting.YELLOW);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(msg));
         }

         return true;
      }
   }

   public void cancelActiveVillageProject() {
      if (this.activeVillageProject != null) {
         this.activeVillageProject = null;
         this.villageProjectMissingItem = null;
      }
   }

   public boolean dismantleVillageStructure(ServerPlayer player, NbtStructureLoader.StructureType type) {
      if (!(this.level() instanceof ServerLevel sl)) {
         return false;
      } else {
         NbtStructureLoader.VillagePlot targetPlot = null;
         double minDistanceSq = Double.MAX_VALUE;

         for (NbtStructureLoader.VillagePlot plot : this.occupiedVillagePlots) {
            if (plot.structureType() == type) {
               double distSq = plot.centerDistanceSqr(player.blockPosition().getX(), player.blockPosition().getZ());
               if (distSq < minDistanceSq) {
                  minDistanceSq = distSq;
                  targetPlot = plot;
               }
            }
         }

         if (targetPlot == null && type == NbtStructureLoader.StructureType.CAMPFIRE_BASE && this.campCenterPos != null) {
            int hw = type.getWidth() / 2;
            int hl = type.getLength() / 2;
            targetPlot = new NbtStructureLoader.VillagePlot(
               this.campCenterPos.getX() - hw, this.campCenterPos.getZ() - hl, this.campCenterPos.getX() + hw, this.campCenterPos.getZ() + hl, type
            );
         }

         if (targetPlot == null) {
            player.sendSystemMessage(
               Component.translatable("message.newcolleaguemod.dismantle.not_found", type.getDisplayNameComponent()).withStyle(ChatFormatting.RED)
            );
            this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
            return false;
         }

         NbtStructureLoader.VillagePlot finalPlot = targetPlot;
         List<BlockPos> villageChests = findNearbyUniqueChests(sl, this.blockPosition(), 48, 16)
            .stream()
            .filter(cp -> !finalPlot.contains(cp.getX(), cp.getZ()))
            .toList();
         BlockPos dropPos = player.blockPosition();
         int y1 = sl.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(finalPlot.minX() - 1, 0, finalPlot.minZ() - 1)).getY();
         int y2 = sl.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(finalPlot.maxX() + 1, 0, finalPlot.minZ() - 1)).getY();
         int y3 = sl.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(finalPlot.minX() - 1, 0, finalPlot.maxZ() + 1)).getY();
         int y4 = sl.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(finalPlot.maxX() + 1, 0, finalPlot.maxZ() + 1)).getY();
         int estimatedGroundY = (y1 + y2 + y3 + y4) / 4 - 1;

         for (AbstractTribalEntity k : sl.getEntitiesOfClass(AbstractTribalEntity.class, this.getBoundingBox().inflate(64.0))) {
            BlockPos bedPos = k.getAssignedBedPos();
            if (bedPos != null && finalPlot.contains(bedPos.getX(), bedPos.getZ())) {
               k.clearAssignedBed();
            }
         }

         int maxY = estimatedGroundY + type.getHeight() + 2;
         int minY = estimatedGroundY - 3;
         MutableBlockPos mpos = new MutableBlockPos();

         for (int y = maxY; y >= minY; y--) {
            for (int x = finalPlot.minX(); x <= finalPlot.maxX(); x++) {
               for (int z = finalPlot.minZ(); z <= finalPlot.maxZ(); z++) {
                  mpos.set(x, y, z);
                  BlockState state = sl.getBlockState(mpos);
                  if (!state.isAir() && !state.is(Blocks.BEDROCK)) {
                     if (state.getBlock() instanceof ChestBlock || state.is(Blocks.BARREL)) {
                        CLAIMED_CHEST_PURPOSES.remove(mpos.immutable());
                        if (sl.getBlockEntity(mpos) instanceof Container c) {
                           for (int i = 0; i < c.getContainerSize(); i++) {
                              ItemStack stack = c.getItem(i);
                              if (!stack.isEmpty()) {
                                 this.depositOrDropDismantledItem(sl, stack, villageChests, dropPos);
                              }
                           }

                           c.clearContent();
                        }
                     }

                     if (state.getBlock() instanceof BedBlock) {
                        CLAIMED_BEDS.remove(mpos.immutable());
                     }

                     BlockEntity be = sl.getBlockEntity(mpos);

                     for (ItemStack drop : Block.getDrops(state, sl, mpos, be, player, ItemStack.EMPTY)) {
                        this.depositOrDropDismantledItem(sl, drop, villageChests, dropPos);
                     }

                     if (y > estimatedGroundY) {
                        sl.setBlock(mpos, Blocks.AIR.defaultBlockState(), 3);
                     } else if (y == estimatedGroundY) {
                        sl.setBlock(mpos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                     } else if (state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.DIRT_PATH)) {
                        sl.setBlock(mpos, Blocks.DIRT.defaultBlockState(), 3);
                     }
                  }
               }
            }
         }

         double centerX = (finalPlot.minX() + finalPlot.maxX()) / 2.0 + 0.5;
         double centerZ = (finalPlot.minZ() + finalPlot.maxZ()) / 2.0 + 0.5;
         sl.sendParticles(ParticleTypes.POOF, centerX, estimatedGroundY + 1.0, centerZ, 40, 2.0, 1.0, 2.0, 0.05);
         sl.playSound(null, centerX, estimatedGroundY + 1.0, centerZ, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.2F, 0.8F);
         sl.playSound(null, centerX, estimatedGroundY + 1.0, centerZ, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.VILLAGER_WORK_MASON, SoundSource.NEUTRAL, 1.0F, 1.0F);
         this.occupiedVillagePlots.remove(finalPlot);
         switch (type) {
            case CAMPFIRE_BASE:
               this.builtStructuresCount = Math.max(0, this.builtStructuresCount - 1);
               this.campCenterPos = null;
               break;
            case TENT:
               this.builtTentsCount = Math.max(0, this.builtTentsCount - 1);
               break;
            case FARM:
               this.builtFarmsCount = Math.max(0, this.builtFarmsCount - 1);
               break;
            case STOREHOUSE:
               this.builtStorehousesCount = Math.max(0, this.builtStorehousesCount - 1);
               break;
            case WATCHTOWER:
               this.builtWatchtowersCount = Math.max(0, this.builtWatchtowersCount - 1);
         }

         this.addProsperity(-20);
         Component speaker = this.getQueenSpeakerComponent();
         Component msg = Component.translatable(
            "message.newcolleaguemod.dismantle.success",
            type.getDisplayNameComponent().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.YELLOW);
         player.sendSystemMessage(speaker.copy().append(msg));
         this.evaluateAndReassignTribeRoles();
         return true;
      }
   }

   public boolean relocateVillageStructure(
      ServerPlayer player, NbtStructureLoader.StructureType type, BlockPos newOrigin, Rotation rot, KoboldTribeVariant variant
   ) {
      if (this.hasActiveVillageProject()) {
         player.sendSystemMessage(
            Component.translatable("message.newcolleaguemod.build.already_active_wait", this.activeVillageProject.getDisplayNameComponent())
               .withStyle(ChatFormatting.RED)
         );
         this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
         return false;
      }

      boolean dismantled = this.dismantleVillageStructure(player, type);
      if (!dismantled) {
         player.sendSystemMessage(Component.translatable("message.newcolleaguemod.relocate.dismantle_failed").withStyle(ChatFormatting.RED));
         return false;
      }

      boolean started = this.startNewVillageProject(type, newOrigin, rot, variant);
      if (started) {
         if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, newOrigin, (SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 1.2F, 1.2F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, newOrigin.getX() + 0.5, newOrigin.getY() + 1.0, newOrigin.getZ() + 0.5, 20, 1.5, 0.8, 1.5, 0.05);
         }

         Component speaker = this.getQueenSpeakerComponent();
         Component msg = Component.translatable(
            "message.newcolleaguemod.relocate.started",
            type.getDisplayNameComponent().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
         ).withStyle(ChatFormatting.GREEN);
         player.sendSystemMessage(speaker.copy().append(msg));
         this.evaluateAndReassignTribeRoles();
         return true;
      } else {
         player.sendSystemMessage(Component.translatable("message.newcolleaguemod.relocate.start_failed").withStyle(ChatFormatting.RED));
         return false;
      }
   }

   private void depositOrDropDismantledItem(ServerLevel sl, ItemStack stack, List<BlockPos> destinationChests, BlockPos dropPos) {
      if (!stack.isEmpty()) {
         ItemStack remaining = stack.copy();

         for (BlockPos chestPos : destinationChests) {
            Container c = getChestContainer(sl, chestPos);
            if (c != null) {
               remaining = addItemToContainer(c, remaining);
               if (remaining.isEmpty()) {
                  break;
               }
            }
         }

         if (!remaining.isEmpty()) {
            Block.popResource(sl, dropPos, remaining);
         }
      }
   }

   public void onStructureCompleted(VillageProject project) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         this.villageProjectMissingItem = null;
         this.builtStructuresCount++;
         if (project.getStructureType() != null) {
            switch (project.getStructureType()) {
               case CAMPFIRE_BASE:
               default:
                  break;
               case TENT:
                  this.builtTentsCount++;
                  break;
               case FARM:
                  this.builtFarmsCount++;
                  break;
               case STOREHOUSE:
                  this.builtStorehousesCount++;
                  break;
               case WATCHTOWER:
                  this.builtWatchtowersCount++;
            }
         }

         this.addProsperity(50);
         BlockPos center = project.getCenter();
         this.inaugurationFestivalTicks = 240;
         this.inaugurationCenterPos = center;
         this.inaugurationStructureName = project.getDisplayName();
         this.inaugurationStructureType = project.getStructureType();
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.2F, 1.0F);
         sl.playSound(null, center.getX(), center.getY(), center.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.2F, 0.9F);
         sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 30, 1.0, 1.0, 1.0, 0.1);
         sl.sendParticles(ParticleTypes.FIREWORK, center.getX() + 0.5, center.getY() + project.getHeight() + 2.5, center.getZ() + 0.5, 35, 0.8, 0.8, 0.8, 0.15);
         sl.playSound(
            null, center.getX(), center.getY() + project.getHeight() + 2.5, center.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 1.2F, 1.0F
         );
         sl.playSound(
            null, center.getX(), center.getY() + project.getHeight() + 2.5, center.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.NEUTRAL, 1.0F, 1.1F
         );

         for (AbstractTribalEntity builderMob : sl.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.getProfession() == AbstractTribalEntity.KoboldProfession.BUILDER && Objects.equals(k.getTribeName(), this.getTribeName())
         )) {
            builderMob.addProfessionXP(75);
            builderMob.triggerHiPlayerAnimation();
            builderMob.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, builderMob.getX(), builderMob.getY() + 1.2, builderMob.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
         }

         this.applyInaugurationStructurePerks(sl, project);

         for (AbstractTribalEntity member : sl.getEntitiesOfClass(
            AbstractTribalEntity.class, this.getBoundingBox().inflate(48.0), k -> k.isAlive() && Objects.equals(k.getTribeName(), this.getTribeName())
         )) {
            member.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            member.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 0));
            member.addEffect(new MobEffectInstance(MobEffects.SATURATION, 100, 0));
         }

         Component structNameComp = project.getDisplayNameComponent();
         Component speaker = this.getQueenSpeakerComponent();
         Component msg = Component.translatable(
            "message.newcolleaguemod.inauguration.started",
            structNameComp.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
            this.getProsperity()
         ).withStyle(ChatFormatting.GREEN);
         if (this.getOwner() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(speaker.copy().append(msg));
            if (sp.distanceToSqr(this) <= 2304.0) {
               sp.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 1200, 0));
               sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
               sp.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 0));
               sp.sendSystemMessage(
                  speaker.copy().append(Component.translatable("message.newcolleaguemod.inauguration.blessing", this.getQueenRankComponent()).withStyle(ChatFormatting.LIGHT_PURPLE))
               );
            }
         } else {
            for (ServerPlayer nearby : sl.getPlayers(p -> p.distanceToSqr(this) <= 2304.0)) {
               nearby.sendSystemMessage(speaker.copy().append(msg));
               nearby.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 1200, 0));
            }
         }

         this.activeVillageProject = null;
      }
   }

   protected void applyInaugurationStructurePerks(ServerLevel sl, VillageProject project) {
      NbtStructureLoader.StructureType type = project.getStructureType();
      if (type != null) {
         BlockPos origin = project.getOrigin();
         int minX = origin.getX();
         int maxX = origin.getX() + project.getWidth();
         int minY = origin.getY();
         int maxY = origin.getY() + project.getHeight();
         int minZ = origin.getZ();
         int maxZ = origin.getZ() + project.getLength();
         MutableBlockPos mpos = new MutableBlockPos();
         switch (type) {
            case CAMPFIRE_BASE:
               if (this.campCenterPos == null) {
                  this.campCenterPos = project.getCenter();
               }

               for (int x = minX; x <= maxX; x++) {
                  for (int y = minY; y <= maxY; y++) {
                     for (int z = minZ; z <= maxZ; z++) {
                        mpos.set(x, y, z);
                        BlockState st = sl.getBlockState(mpos);
                        if (st.getBlock() instanceof CampfireBlock && !(Boolean)st.getValue(CampfireBlock.LIT)) {
                           sl.setBlock(mpos, (BlockState)st.setValue(CampfireBlock.LIT, true), 3);
                           sl.playSound(null, mpos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                           sl.playSound(null, mpos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
                           sl.sendParticles(ParticleTypes.FLAME, x + 0.5, y + 0.5, z + 0.5, 12, 0.2, 0.2, 0.2, 0.05);
                        }
                     }
                  }
               }
               break;
            case TENT:
               sl.playSound(null, project.getCenter(), (SoundEvent)SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.NEUTRAL, 1.2F, 1.2F);
               sl.playSound(null, project.getCenter(), (SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 1.2F, 1.4F);
               break;
            case FARM:
               for (int x = minX; x <= maxX; x++) {
                  for (int y = minY; y <= maxY; y++) {
                     for (int z = minZ; z <= maxZ; z++) {
                        mpos.set(x, y, z);
                        BlockState st = sl.getBlockState(mpos);
                        if (st.getBlock() instanceof CropBlock crop) {
                           int currentAge = crop.getAge(st);
                           int maxAge = crop.getMaxAge();
                           if (currentAge < maxAge) {
                              int newAge = Math.min(maxAge, currentAge + 2);
                              sl.setBlock(mpos, crop.getStateForAge(newAge), 3);
                              sl.levelEvent(1505, mpos, 0);
                           }
                        }
                     }
                  }
               }
               break;
            case STOREHOUSE:
               for (int x = minX; x <= maxX; x++) {
                  for (int y = minY; y <= maxY; y++) {
                     for (int z = minZ; z <= maxZ; z++) {
                        mpos.set(x, y, z);
                        Container container = KoboldGirlEntity.getChestContainer(sl, mpos);
                        if (container != null) {
                           KoboldGirlEntity.addItemToContainer(container, new ItemStack(Items.BREAD, 8));
                           KoboldGirlEntity.addItemToContainer(container, new ItemStack(Items.COOKED_BEEF, 4));
                           KoboldGirlEntity.addItemToContainer(container, new ItemStack(Items.APPLE, 4));
                           container.setChanged();
                           sl.playSound(null, mpos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.8F, 1.0F);
                           break;
                        }
                     }
                  }
               }
               break;
            case WATCHTOWER:
               sl.playSound(null, project.getCenter(), (SoundEvent)SoundEvents.RAID_HORN.value(), SoundSource.NEUTRAL, 1.5F, 1.0F);

               for (AbstractTribalEntity guard : sl.getEntitiesOfClass(
                  AbstractTribalEntity.class,
                  this.getBoundingBox().inflate(64.0),
                  k -> k.isAlive() && k.isDefender() && Objects.equals(k.getTribeName(), this.getTribeName())
               )) {
                  guard.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 1200, 0));
                  guard.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
                  sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, guard.getX(), guard.getY() + 1.2, guard.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
               }
         }
      }
   }

   protected void tickInaugurationFestival() {
      if (this.level() instanceof ServerLevel sl) {
         this.inaugurationFestivalTicks--;
         if (this.inaugurationFestivalTicks % 30 == 0) {
            this.triggerHiPlayerAnimation();
            this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 8, 0.4, 0.5, 0.4, 0.05);
            if (this.inaugurationCenterPos != null) {
               sl.sendParticles(
                  ParticleTypes.NOTE,
                  this.inaugurationCenterPos.getX() + 0.5,
                  this.inaugurationCenterPos.getY() + 2.0,
                  this.inaugurationCenterPos.getZ() + 0.5,
                  3,
                  0.5,
                  0.5,
                  0.5,
                  0.05
               );
            }
         }

         if (this.inaugurationFestivalTicks % 60 == 0 && this.inaugurationCenterPos != null) {
            sl.sendParticles(
               ParticleTypes.FIREWORK,
               this.inaugurationCenterPos.getX() + 0.5,
               this.inaugurationCenterPos.getY() + 3.5,
               this.inaugurationCenterPos.getZ() + 0.5,
               28,
               0.6,
               0.6,
               0.6,
               0.12
            );
            sl.playSound(null, this.inaugurationCenterPos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 1.1F, 1.0F);
            sl.playSound(null, this.inaugurationCenterPos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.NEUTRAL, 0.9F, 1.1F);
         }

         if (this.inaugurationFestivalTicks == 0) {
            Component speaker = this.getQueenSpeakerComponent();
            Component structComp = this.inaugurationStructureType != null
               ? this.inaugurationStructureType.getDisplayNameComponent()
               : Component.literal(this.inaugurationStructureName);
            Component msg = Component.translatable(
               "message.newcolleaguemod.inauguration.finished",
               structComp.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
            ).withStyle(ChatFormatting.GREEN);
            if (this.getOwner() instanceof ServerPlayer sp) {
               sp.sendSystemMessage(speaker.copy().append(msg));
            } else {
               for (ServerPlayer nearby : sl.getPlayers(p -> p.distanceToSqr(this) <= 2304.0)) {
                  nearby.sendSystemMessage(speaker.copy().append(msg));
               }
            }

            this.inaugurationCenterPos = null;
            this.inaugurationStructureName = "";
            this.inaugurationStructureType = null;
         }
      }
   }

   public boolean isFestivalActive() {
      if (this.isAnyQueen()) {
         return this.inaugurationFestivalTicks > 0;
      }

      AbstractTribalEntity queen = this.getTribeQueen();
      return queen != null && queen.isFestivalActive();
   }

   public @Nullable BlockPos getInaugurationCenter() {
      if (this.isAnyQueen()) {
         return this.inaugurationCenterPos;
      }

      AbstractTribalEntity queen = this.getTribeQueen();
      return queen != null ? queen.getInaugurationCenter() : null;
   }

   public String getInaugurationStructureName() {
      if (this.isAnyQueen()) {
         return this.inaugurationStructureName;
      }

      AbstractTribalEntity queen = this.getTribeQueen();
      return queen != null ? queen.getInaugurationStructureName() : "";
   }

   public NbtStructureLoader.@Nullable StructureType getInaugurationStructureType() {
      if (this.isAnyQueen()) {
         return this.inaugurationStructureType;
      }

      AbstractTribalEntity queen = this.getTribeQueen();
      return queen != null ? queen.getInaugurationStructureType() : null;
   }

   public int getInaugurationFestivalTicks() {
      if (this.isAnyQueen()) {
         return this.inaugurationFestivalTicks;
      }

      AbstractTribalEntity queen = this.getTribeQueen();
      return queen != null ? queen.getInaugurationFestivalTicks() : 0;
   }

   public void serverVillageTick() {
      if (this.isAnyQueen() && !this.level().isClientSide()) {
         this.tickQueenSovereignAura();
         if (this.tickCount % 600 == 0) {
            int bonus = 1;
            List<AbstractTribalEntity> tribe = this.level()
               .getEntitiesOfClass(
                  AbstractTribalEntity.class, this.getBoundingBox().inflate(64.0), kx -> kx.isAlive() && Objects.equals(kx.getTribeName(), this.getTribeName())
               );
            boolean hasFarmer = false;
            boolean hasHunter = false;
            boolean hasGuard = false;

            for (AbstractTribalEntity k : tribe) {
               if (k.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
                  hasFarmer = true;
               }

               if (k.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER) {
                  hasHunter = true;
               }

               if (k.isDefender()) {
                  hasGuard = true;
               }
            }

            if (hasFarmer) {
               bonus++;
            }

            if (hasHunter) {
               bonus++;
            }

            if (hasGuard) {
               bonus++;
            }

            this.addProsperity(bonus);
         }

         if (this.tickCount % 200 == 0) {
            this.evaluateAndReassignTribeRoles();
            if (this.isOwned() && this.isAutonomousBuildingEnabled()) {
               if (this.activeVillageProject == null) {
                  NbtStructureLoader.StructureType nextType = this.determineNextPlannedStructure();
                  if (nextType != null) {
                     this.startNewVillageProject(nextType);
                  }
               } else if (this.activeVillageProject.isCompleted()) {
                  this.onStructureCompleted(this.activeVillageProject);
               }
            } else if (this.activeVillageProject != null && this.activeVillageProject.isCompleted()) {
               this.onStructureCompleted(this.activeVillageProject);
            }
         }
      }
   }

   public void tickQueenSovereignAura() {
      if (this.isAnyQueen() && !this.level().isClientSide() && this.level() instanceof ServerLevel sl) {
         int villageTierLevel = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
         double auraRadius = villageTierLevel >= 4 ? 40.0 : (villageTierLevel == 3 ? 32.0 : 24.0);
         List<AbstractTribalEntity> tribeMembers = sl.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(auraRadius),
            k -> k.isAlive() && (Objects.equals(k.getTribeName(), this.getTribeName()) || k == this || k.getTribeQueen() == this)
         );
         boolean hasEnemiesNearby = this.hasNearbyHostiles(sl, 24.0);

         for (AbstractTribalEntity member : tribeMembers) {
            if (villageTierLevel >= 1) {
               member.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0, false, false));
            }

            if (villageTierLevel >= 2 && this.tickCount % 100 == 0 && member.getHealth() < member.getMaxHealth() && member.getTarget() == null) {
               member.heal(1.0F);
               sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, member.getX(), member.getY() + 1.1, member.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
            }

            if (villageTierLevel >= 3) {
               if (this.tickCount % 80 == 0 && member.getHealth() < member.getMaxHealth() && member.getTarget() == null) {
                  member.heal(1.0F);
               }

               if (hasEnemiesNearby && member.isDefender()) {
                  member.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0, false, false));
                  member.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0, false, false));
               }
            }

            if (villageTierLevel >= 4) {
               member.addEffect(new MobEffectInstance(MobEffects.HASTE, 200, 0, false, false));
               member.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0, false, false));
               member.addEffect(new MobEffectInstance(MobEffects.LUCK, 200, 0, false, false));
               if (hasEnemiesNearby && member.isDefender()) {
                  member.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 1, false, false));
               }
            }
         }

         if (this.tickCount % 60 == 0) {
            if (villageTierLevel >= 4) {
               sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 4, 0.3, 0.4, 0.3, 0.02);
               sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 3, 0.2, 0.3, 0.2, 0.02);
            } else if (villageTierLevel >= 3) {
               sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2, this.getZ(), 4, 0.3, 0.3, 0.3, 0.05);
            }
         }
      }
   }

   public int getTribeMemberCount() {
      Level var2;
      if ((var2 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var2;
         String tribeName = this.getTribeName();
         Player owner = this.getOwner();
         List members = sl.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive()
               && (
                  !tribeName.isEmpty() && Objects.equals(k.getTribeName(), tribeName)
                     || owner != null && k.isOwnedBy(owner)
                     || k == this
                     || k.getTribeQueen() == this
               )
         );
         return Math.max(1, members.size());
      } else {
         return 1;
      }
   }

   public boolean hasBuiltCampfire() {
      return this.hasBuiltStructure(NbtStructureLoader.StructureType.CAMPFIRE_BASE);
   }

   public boolean isStructureTypeUnlocked(NbtStructureLoader.StructureType type) {
      return this.getStructureLockReason(type) == null;
   }

   public @Nullable String getStructureLockReason(NbtStructureLoader.StructureType type) {
      boolean hasCampfire = this.hasBuiltCampfire();
      int memberCount = this.getTribeMemberCount();
      int tentsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.TENT);
      int farmsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.FARM);
      int storehousesCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.STOREHOUSE);
      switch (type) {
         case CAMPFIRE_BASE:
            if (hasCampfire) {
               return "El Campamento Central ya ha sido establecido.";
            }

            return null;
         case TENT:
            if (!hasCampfire) {
               return "Requiere construir primero el Campamento Central.";
            }

            return null;
         case FARM:
            if (!hasCampfire) {
               return "Requiere construir primero el Campamento Central.";
            } else {
               if (tentsCount < Math.min(1, memberCount)) {
                  return "Requiere construir primero viviendas para las súbditas (" + tentsCount + "/" + memberCount + ").";
               }

               return null;
            }
         case STOREHOUSE:
            if (!hasCampfire) {
               return "Requiere construir primero el Campamento Central.";
            } else {
               if (farmsCount < 1) {
                  return "Requiere construir primero al menos una Granja Comunal.";
               }

               return null;
            }
         case WATCHTOWER:
            if (!hasCampfire) {
               return "Requiere construir primero el Campamento Central.";
            } else {
               if (storehousesCount < 1) {
                  return "Requiere construir primero un Depósito de Suministros.";
               }

               return null;
            }
         default:
            return null;
      }
   }

   public NbtStructureLoader.@Nullable StructureType determineNextPlannedStructure() {
      if (!this.hasBuiltCampfire()) {
         return NbtStructureLoader.StructureType.CAMPFIRE_BASE;
      }

      int memberCount = this.getTribeMemberCount();
      int tentsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.TENT);
      int storehousesCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.STOREHOUSE);
      int farmsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.FARM);
      int towersCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.WATCHTOWER);
      if (tentsCount < memberCount) {
         return NbtStructureLoader.StructureType.TENT;
      }

      if (farmsCount == 0) {
         return NbtStructureLoader.StructureType.FARM;
      }

      if (storehousesCount == 0) {
         return NbtStructureLoader.StructureType.STOREHOUSE;
      }

      if (towersCount < 4) {
         return NbtStructureLoader.StructureType.WATCHTOWER;
      }

      VillageTier tier = this.getVillageTier();
      if (tier.getLevel() >= 2) {
         if (farmsCount < 2 && memberCount >= 4) {
            return NbtStructureLoader.StructureType.FARM;
         }

         if (storehousesCount < 2 && this.builtStructuresCount >= 8) {
            return NbtStructureLoader.StructureType.STOREHOUSE;
         }
      }

      if (tier.getLevel() >= 3) {
         if (towersCount < 8 && this.builtStructuresCount < 16) {
            return NbtStructureLoader.StructureType.WATCHTOWER;
         }

         if (farmsCount < 3 && memberCount >= 6) {
            return NbtStructureLoader.StructureType.FARM;
         }

         if (storehousesCount < 3) {
            return NbtStructureLoader.StructureType.STOREHOUSE;
         }
      }

      return null;
   }

   public Map<Item, Integer> countTribeAvailableMaterials(Set<Item> neededItems) {
      Map<Item, Integer> counts = new HashMap<>();
      Level var4;
      if (!((var4 = this.level()) instanceof ServerLevel)) {
         return counts;
      }

      ServerLevel sl = (ServerLevel)var4;
      BlockPos center = this.getCampCenterPos();

      for (BlockPos cp : findNearbyUniqueChests(sl, center != null ? center : this.blockPosition(), 48, 12)) {
         Container container = KoboldGirlEntity.getChestContainer(sl, cp);
         if (container != null) {
            for (int i = 0; i < container.getContainerSize(); i++) {
               ItemStack st = container.getItem(i);
               if (!st.isEmpty() && neededItems.contains(st.getItem())) {
                  counts.merge(st.getItem(), st.getCount(), Integer::sum);
               }
            }
         }
      }

      String tribeName = this.getTribeName();
      Player owner = this.getOwner();

      for (AbstractTribalEntity m : sl.getEntitiesOfClass(
         AbstractTribalEntity.class,
         this.getBoundingBox().inflate(64.0),
         k -> k.isAlive()
            && (
               !tribeName.isEmpty() && Objects.equals(k.getTribeName(), tribeName)
                  || owner != null && k.isOwnedBy(owner)
                  || k == this
                  || k.getTribeQueen() == this
            )
      )) {
         for (int i = 0; i < m.getInventory().getContainerSize(); i++) {
            ItemStack st = m.getInventory().getItem(i);
            if (!st.isEmpty() && neededItems.contains(st.getItem())) {
               counts.merge(st.getItem(), st.getCount(), Integer::sum);
            }
         }
      }

      return counts;
   }

   public void openTribalBuildingScreen(ServerPlayer player) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         int queenId = this.getId();
         String title = this.getQueenTitle();
         String tribe = this.getTribeName();
         boolean autoBuild = this.isAutonomousBuildingEnabled();
         int builders = this.getDesignatedBuilderCount();
         int prosp = this.getProsperity();
         int tierLevel = this.getVillageTier().getLevel();
         boolean hasCampfire = this.hasBuiltCampfire();
         int tents = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.TENT);
         int farms = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.FARM);
         int storehouses = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.STOREHOUSE);
         int watchtowers = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.WATCHTOWER);
         int memberCount = this.getTribeMemberCount();
         boolean hasActive = this.activeVillageProject != null && !this.activeVillageProject.isCompleted();
         String activeName = hasActive ? this.activeVillageProject.getDisplayName() : "";
         int activeProg = hasActive ? this.activeVillageProject.getBuildIndex() * 100 / Math.max(1, this.activeVillageProject.getTotalBlocks()) : 0;
         String activeMissing = hasActive && this.villageProjectMissingItem != null
            ? new ItemStack(this.villageProjectMissingItem).getHoverName().getString()
            : "";
         KoboldTribeVariant defaultVariant = KoboldTribeVariant.byId(this.getTribeVariant());
         List<OpenTribalBuildingPayload.StructureData> structureDataList = new ArrayList<>();
         KoboldTribeVariant[] var26;
         int var25 = (var26 = KoboldTribeVariant.values()).length;

         for (int var24 = 0; var24 < var25; var24++) {
            KoboldTribeVariant variant = var26[var24];
            NbtStructureLoader.StructureType[] var30;
            int var29 = (var30 = NbtStructureLoader.StructureType.values()).length;

            for (int var28 = 0; var28 < var29; var28++) {
               NbtStructureLoader.StructureType type = var30[var28];
               boolean unlocked = this.isStructureTypeUnlocked(type);
               String lockReason = this.getStructureLockReason(type);
               if (lockReason == null) {
                  lockReason = "";
               }

               Vec3i dims = NbtStructureLoader.getDimensions(sl, type, variant);
               Map<Item, Integer> neededSummary = NbtStructureLoader.getRequiredMaterialsSummary(sl, type, variant);
               Map<Item, Integer> availableSummary = this.countTribeAvailableMaterials(neededSummary.keySet());
               List<OpenTribalBuildingPayload.MaterialInfo> matInfoList = new ArrayList<>();

               for (Entry<Item, Integer> entry : neededSummary.entrySet()) {
                  Item item = entry.getKey();
                  int req = entry.getValue();
                  int avail = availableSummary.getOrDefault(item, 0);
                  matInfoList.add(new OpenTribalBuildingPayload.MaterialInfo(BuiltInRegistries.ITEM.getId(item), req, avail));
               }

               List<NbtStructureLoader.BlueprintEntry> blueprintEntries = NbtStructureLoader.loadEntries(sl, type, variant);
               List<OpenTribalBuildingPayload.PreviewBlock> previewBlocks = new ArrayList<>();

               for (NbtStructureLoader.BlueprintEntry be : blueprintEntries) {
                  previewBlocks.add(new OpenTribalBuildingPayload.PreviewBlock((byte)be.relX(), (byte)be.relY(), (byte)be.relZ(), Block.getId(be.state())));
               }

               structureDataList.add(
                  new OpenTribalBuildingPayload.StructureData(
                     type.ordinal(),
                     variant.getId(),
                     type.getDisplayName(),
                     dims.getX(),
                     dims.getY(),
                     dims.getZ(),
                     unlocked,
                     lockReason,
                     matInfoList,
                     previewBlocks
                  )
               );
            }
         }

         OpenTribalBuildingPayload payload = new OpenTribalBuildingPayload(
            queenId,
            title,
            tribe,
            autoBuild,
            builders,
            prosp,
            tierLevel,
            hasCampfire,
            tents,
            farms,
            storehouses,
            watchtowers,
            memberCount,
            hasActive,
            activeName,
            activeProg,
            activeMissing,
            defaultVariant.getId(),
            structureDataList
         );
         PacketDistributor.sendToPlayer(player, payload, new CustomPacketPayload[0]);
      }
   }

   public void handleBuildingAction(ServerPlayer player, TribalBuildingActionPayload payload) {
      Level var4;
      if (this.isAnyQueen() && this.isAlive() && (var4 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var4;
         Player owner = this.getOwner();
         if (owner != null && !player.equals(owner)) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.only_governor").withStyle(ChatFormatting.RED));
         } else {
            switch (payload.actionType()) {
               case 1: {
                  if (payload.structureTypeOrdinal() < 0 || payload.structureTypeOrdinal() >= NbtStructureLoader.StructureType.values().length) {
                     return;
                  }

                  NbtStructureLoader.StructureType type = NbtStructureLoader.StructureType.values()[payload.structureTypeOrdinal()];
                  if (!this.isStructureTypeUnlocked(type)) {
                     Component reason = this.getStructureLockReasonComponent(type);
                     player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.cannot_build", type.getDisplayNameComponent(), reason).withStyle(ChatFormatting.RED));
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  if (this.activeVillageProject != null && !this.activeVillageProject.isCompleted()) {
                     player.sendSystemMessage(
                        Component.translatable("message.newcolleaguemod.build.already_active_wait", this.activeVillageProject.getDisplayNameComponent())
                           .withStyle(ChatFormatting.RED)
                     );
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  KoboldTribeVariant buildVariant = KoboldTribeVariant.byId(payload.variantOrdinal());
                  boolean started = this.startNewVillageProject(type, null, Rotation.NONE, buildVariant);
                  if (started) {
                     this.evaluateAndReassignTribeRoles();
                     this.openTribalBuildingScreen(player);
                  }
                  break;
               }
               case 2: {
                  if (payload.structureTypeOrdinal() < 0 || payload.structureTypeOrdinal() >= NbtStructureLoader.StructureType.values().length) {
                     return;
                  }

                  NbtStructureLoader.StructureType type = NbtStructureLoader.StructureType.values()[payload.structureTypeOrdinal()];
                  if (!this.isStructureTypeUnlocked(type)) {
                     Component reason = this.getStructureLockReasonComponent(type);
                     player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.cannot_build", type.getDisplayNameComponent(), reason).withStyle(ChatFormatting.RED));
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  if (this.activeVillageProject != null && !this.activeVillageProject.isCompleted()) {
                     player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.already_active", this.activeVillageProject.getDisplayNameComponent()).withStyle(ChatFormatting.RED));
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  BlockPos targetPos = payload.targetPos();

                  Rotation rot = switch (payload.rotationIndex()) {
                     case 1 -> Rotation.CLOCKWISE_90;
                     case 2 -> Rotation.CLOCKWISE_180;
                     case 3 -> Rotation.COUNTERCLOCKWISE_90;
                     default -> Rotation.NONE;
                  };
                  KoboldTribeVariant buildVariant = KoboldTribeVariant.byId(payload.variantOrdinal());
                  boolean started = this.startNewVillageProject(type, targetPos, rot, buildVariant);
                  if (started) {
                     this.evaluateAndReassignTribeRoles();
                  }
                  break;
               }
               case 3:
                  boolean newState = !this.isAutonomousBuildingEnabled();
                  this.setAutonomousBuildingEnabled(newState);
                  Component stateComp = Component.translatable(
                     newState ? "message.newcolleaguemod.build.auto_on" : "message.newcolleaguemod.build.auto_off"
                  );
                  player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.auto_mode", this.getTribeName(), stateComp));
                  this.playSound((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.0F);
                  this.openTribalBuildingScreen(player);
                  break;
               case 4:
                  int count = Math.max(1, Math.min(5, payload.builderCount()));
                  this.setDesignatedBuilderCount(count);
                  this.evaluateAndReassignTribeRoles();
                  player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.builders_set", this.getTribeName(), count));
                  this.playSound((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.0F);
                  this.openTribalBuildingScreen(player);
                  break;
               case 5:
                  this.cancelActiveVillageProject();
                  player.sendSystemMessage(Component.translatable("message.newcolleaguemod.build.cancelled").withStyle(ChatFormatting.YELLOW));
                  this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                  this.openTribalBuildingScreen(player);
                  break;
               case 6: {
                  if (payload.structureTypeOrdinal() < 0 || payload.structureTypeOrdinal() >= NbtStructureLoader.StructureType.values().length) {
                     return;
                  }

                  NbtStructureLoader.StructureType type = NbtStructureLoader.StructureType.values()[payload.structureTypeOrdinal()];
                  if (this.hasActiveVillageProject()) {
                     player.sendSystemMessage(
                        Component.translatable("message.newcolleaguemod.build.already_active_dismantle", this.activeVillageProject.getDisplayNameComponent())
                           .withStyle(ChatFormatting.RED)
                     );
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  boolean dismantled = this.dismantleVillageStructure(player, type);
                  if (dismantled) {
                     this.openTribalBuildingScreen(player);
                  }
                  break;
               }
               case 7: {
                  if (payload.structureTypeOrdinal() < 0 || payload.structureTypeOrdinal() >= NbtStructureLoader.StructureType.values().length) {
                     return;
                  }

                  NbtStructureLoader.StructureType type = NbtStructureLoader.StructureType.values()[payload.structureTypeOrdinal()];
                  if (this.hasActiveVillageProject()) {
                     player.sendSystemMessage(
                        Component.translatable("message.newcolleaguemod.build.already_active_relocate", this.activeVillageProject.getDisplayNameComponent())
                           .withStyle(ChatFormatting.RED)
                     );
                     this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
                     return;
                  }

                  BlockPos targetPos = payload.targetPos();

                  Rotation rot = switch (payload.rotationIndex()) {
                     case 1 -> Rotation.CLOCKWISE_90;
                     case 2 -> Rotation.CLOCKWISE_180;
                     case 3 -> Rotation.COUNTERCLOCKWISE_90;
                     default -> Rotation.NONE;
                  };
                  KoboldTribeVariant buildVariant = KoboldTribeVariant.byId(payload.variantOrdinal());
                  this.relocateVillageStructure(player, type, targetPos, rot, buildVariant);
                  break;
               }
            }
         }
      }
   }

   public boolean hasActiveVillageProject() {
      return this.activeVillageProject != null && !this.activeVillageProject.isCompleted();
   }

   public void evaluateAndReassignTribeRoles() {
      Level var2;
      if (this.isAnyQueen() && (var2 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var2;
         List<AbstractTribalEntity> tribe = sl.getEntitiesOfClass(
            AbstractTribalEntity.class, this.getBoundingBox().inflate(64.0), k -> k.isAlive() && Objects.equals(k.getTribeName(), this.getTribeName())
         );
         if (!tribe.isEmpty()) {
            QueenRoleManager.evaluateAndAssignRoles(this, tribe);
         }
      }
   }

   public int countCommunityFood(ServerLevel level, int radius) {
      int food = 0;

      for (BlockPos chestPos : findNearbyUniqueChests(level, this.blockPosition(), radius, 6)) {
         Container c = getChestContainer(level, chestPos);
         if (c != null) {
            for (int i = 0; i < c.getContainerSize(); i++) {
               ItemStack stack = c.getItem(i);
               if (stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)) {
                  food += stack.getCount();
               }
            }
         }
      }

      return food;
   }

   public boolean hasNearbyHostiles(ServerLevel level, double radius) {
      List<LivingEntity> hostiles = level.getEntitiesOfClass(
         LivingEntity.class, this.getBoundingBox().inflate(radius), e -> e.isAlive() && (e instanceof Monster || e instanceof Enemy)
      );
      return !hostiles.isEmpty();
   }

   public @Nullable BlockPos getGuardPosition() {
      return this.guardPosition;
   }

   public void setGuardPosition(@Nullable BlockPos pos) {
      this.guardPosition = pos;
   }

   public @Nullable Component getStructureLockReasonComponent(NbtStructureLoader.StructureType type) {
      boolean hasCampfire = this.hasBuiltCampfire();
      int tentsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.TENT);
      int farmsCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.FARM);
      int storehousesCount = this.getBuiltStructuresCount(NbtStructureLoader.StructureType.STOREHOUSE);
      int memberCount = this.getTribeMemberCount();
      return switch (type) {
         case TENT -> !hasCampfire ? Component.translatable("structure_lock.newcolleaguemod.require_campfire") : null;
         case FARM -> !hasCampfire
            ? Component.translatable("structure_lock.newcolleaguemod.require_campfire")
            : (tentsCount < Math.min(1, memberCount) ? Component.translatable("structure_lock.newcolleaguemod.require_tents", tentsCount, memberCount) : null);
         case STOREHOUSE -> !hasCampfire
            ? Component.translatable("structure_lock.newcolleaguemod.require_campfire")
            : (farmsCount < 1 ? Component.translatable("structure_lock.newcolleaguemod.require_farm") : null);
         case WATCHTOWER -> !hasCampfire
            ? Component.translatable("structure_lock.newcolleaguemod.require_campfire")
            : (storehousesCount < 1 ? Component.translatable("structure_lock.newcolleaguemod.require_storehouse") : null);
         default -> null;
      };
   }

   public void updateRulerCustomName() {
      if (this.isAnyQueen()) {
         String given = this.getCustomGivenName();
         boolean hasGiven = !given.isEmpty();
         int qTier = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;

         String qTierIcon = switch (qTier) {
            case 2 -> "⭐ ";
            case 3 -> "⭐⭐ ";
            case 4 -> "\ud83d\udc51 ";
            default -> "";
         };
         MutableComponent qRankComp = this.isSurvivorQueen()
            ? Component.translatable("queen_title.newcolleaguemod.survivor", this.getQueenRankComponent())
            : this.getQueenRankComponent();
         MutableComponent qTitleComp = Component.literal(qTierIcon).append(qRankComp);
         Component nameComp = (hasGiven ? Component.literal(given + " [").append(qTitleComp).append("]") : qTitleComp).withStyle(ChatFormatting.GOLD);
         this.setCustomName(nameComp);
         this.setCustomNameVisible(true);
      } else {
         if (this.isOwned()) {
            String given = this.getCustomGivenName();
            boolean hasGiven = !given.isEmpty();
            ChatFormatting color = this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN;
            int tier = this.getProfessionTier();

            String tierIcon = switch (tier) {
               case 2 -> "⭐ ";
               case 3 -> "⭐⭐ ";
               case 4 -> "\ud83d\udc51 ";
               default -> "";
            };
            if (this.isRebel()) {
               MutableComponent rankTitleComp = this.getProfessionRankTitleComponent();
               MutableComponent rebelRoleComp = this.getProfession() != AbstractTribalEntity.KoboldProfession.NONE
                  ? Component.literal(tierIcon).append(Component.translatable("entity_name.newcolleaguemod.rebel_role", rankTitleComp))
                  : Component.translatable("entity_name.newcolleaguemod.rebel");
               Component nameComp = (hasGiven ? Component.literal(given + " [").append(rebelRoleComp).append("]") : rebelRoleComp).withStyle(ChatFormatting.RED);
               this.setCustomName(nameComp);
               this.setCustomNameVisible(true);
            } else {
               if (this.getProfession() != AbstractTribalEntity.KoboldProfession.NONE) {
                  MutableComponent profTitleComp = Component.literal(tierIcon).append(this.getProfessionRankTitleComponent());
                  Component nameComp = (hasGiven ? Component.literal(given + " [").append(profTitleComp).append("]") : profTitleComp).withStyle(color);
                  this.setCustomName(nameComp);
               } else {
                  String displayName = hasGiven ? given : "Kobold Girl";
                  this.setCustomName(Component.literal(displayName).withStyle(color));
               }

               this.setCustomNameVisible(true);
            }
         }
      }
   }

   public boolean isDefender() {
      AbstractTribalEntity.KoboldProfession prof = this.getProfession();
      return prof == AbstractTribalEntity.KoboldProfession.GUARD
         || prof == AbstractTribalEntity.KoboldProfession.VIGILANT
         || prof == AbstractTribalEntity.KoboldProfession.SORCERESS;
   }

   public boolean isDownedQueen() {
      return (Boolean)this.entityData.get(DATA_IS_DOWNED_QUEEN);
   }

   public void setDownedQueen(boolean downed) {
      this.entityData.set(DATA_IS_DOWNED_QUEEN, downed);
   }

   public boolean isMarkedForExecution() {
      return (Boolean)this.entityData.get(DATA_IS_MARKED_FOR_EXECUTION);
   }

   public void setMarkedForExecution(boolean marked) {
      this.entityData.set(DATA_IS_MARKED_FOR_EXECUTION, marked);
   }

   public boolean isMagicUser() {
      return this.isAnyQueen() || this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS;
   }

   public boolean isSorceress() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS;
   }

   public static String getPlayerPrimaryTribe(Player player) {
      if (player == null) {
         return "";
      }

      String stored = player.getPersistentData().getString("PlayerOwnedTribe").orElse("");
      if (!stored.isEmpty()) {
         return stored;
      }

      String pending = player.getPersistentData().getString("PendingQueenSoulTribe").orElse("");
      if (!pending.isEmpty()) {
         return pending;
      }

      Level var4;
      if ((var4 = player.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var4;

         for (Entity e : sl.getAllEntities()) {
            if (e instanceof AbstractTribalEntity k && k.isAlive() && k.isOwnedBy(player) && k.hasTribe()) {
               String t = k.getTribeName();
               player.getPersistentData().putString("PlayerOwnedTribe", t);
               return t;
            }
         }
      }

      return "";
   }

   public static boolean doesPlayerOwnAnyTribe(Player player) {
      return !getPlayerPrimaryTribe(player).isEmpty();
   }

   public static void annexTribeToPlayer(
      ServerLevel serverLevel, Player player, String oldTribeName, String newTribeName, @Nullable AbstractTribalEntity excludedEntity
   ) {
      if (serverLevel != null && player != null) {
         for (AbstractTribalEntity member : serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            player.getBoundingBox().inflate(128.0),
            k -> k != excludedEntity && k.isAlive() && (oldTribeName.isEmpty() || oldTribeName.equals(k.getTribeName()))
         )) {
            member.setTribeName(newTribeName);
            member.setOwnerUUID(player.getUUID());
            member.setRebel(false);
            member.setCommandStance(AbstractTribalEntity.CommandStance.WORK);
            member.setGuardPosition(null);
            member.setProfessionTier(1);
            member.setProfessionXP(0);
            member.setPersistenceRequired();
            member.setTarget(null);
            member.unequipHands();
            member.updateRulerCustomName();
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, member.getX(), member.getY() + 1.2, member.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            serverLevel.sendParticles(ParticleTypes.HEART, member.getX(), member.getY() + 1.0, member.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
         }

         serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
         serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
      }
   }

   public void enterDownedQueenState(Player player) {
      this.setHealth(1.0F);
      this.setDownedQueen(true);
      this.setMarkedForExecution(false);
      this.playerDuelTargetUUID = null;
      this.duelArenaCenter = null;
      this.setTarget(null);
      this.unequipHands();
      this.getNavigation().stop();
      this.setDeltaMovement(Vec3.ZERO);
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         sl.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 0.8, this.getZ(), 25, 0.4, 0.5, 0.4, 0.1);
         sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.0, this.getZ(), 20, 0.4, 0.4, 0.4, 0.15);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.0F, 0.8F);
         sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9F, 1.2F);
      }

      player.sendSystemMessage(
         Component.translatable("message.newcolleaguemod.queen.downed", this.getQueenRankComponent())
            .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD})
      );
   }

   public void executeJudgment(ServerPlayer player, boolean spare) {
      Level var4;
      if (player != null && (var4 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var4;
         if (spare) {
            String primaryTribe = getPlayerPrimaryTribe(player);
            String oldTribe = this.getTribeName();
            this.setDownedQueen(false);
            this.setMarkedForExecution(false);
            this.setQueen(false);
            this.setSurvivorQueen(false);
            this.setProfession(AbstractTribalEntity.KoboldProfession.SORCERESS);
            this.setTribeName(primaryTribe);
            this.setOwnerUUID(player.getUUID());
            this.setPersistenceRequired();
            this.setHealth(this.getMaxHealth());
            this.updateRulerCustomName();
            this.unequipHands();
            this.purgeWeaponsAndToolsForMagicUser();
            MutableComponent speakerName = this.getCustomGivenName().isEmpty()
               ? AbstractTribalEntity.KoboldProfession.SORCERESS.getDisplayNameComponent()
               : Component.literal(this.getCustomGivenName());
            Component speaker = Component.literal("<").append(speakerName).append("> ").withStyle(ChatFormatting.LIGHT_PURPLE);
            Component msg = Component.translatable("message.newcolleaguemod.judgment.spared", primaryTribe)
               .withStyle(new ChatFormatting[]{ChatFormatting.GREEN, ChatFormatting.BOLD});
            player.sendSystemMessage(speaker.copy().append(msg));
            annexTribeToPlayer(sl, player, oldTribe, primaryTribe, this);
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 40, 0.5, 0.5, 0.5, 0.15);
            sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            int curLevel = player.getPersistentData().getInt("UnlockedBaculoLevel").orElse(1);
            if (curLevel < 7) {
               BaculoItem.upgradePlayerStaff(player, curLevel + 1);
            }
         } else {
            this.setMarkedForExecution(true);
            Component speaker = this.getQueenSpeakerComponent();
            Component msg = Component.translatable("message.newcolleaguemod.judgment.executed_quote")
               .withStyle(new ChatFormatting[]{ChatFormatting.DARK_RED, ChatFormatting.ITALIC});
            player.sendSystemMessage(speaker.copy().append(msg));
            player.sendSystemMessage(
               Component.translatable("message.newcolleaguemod.judgment.sentenced", this.getQueenRankComponent())
                  .withStyle(new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.BOLD})
            );
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.8, this.getZ(), 15, 0.3, 0.4, 0.3, 0.05);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 0.6F, 1.6F);
         }
      }
   }

   public boolean isCivilian() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.NONE;
   }

   public boolean isFarmer() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
   }

   public boolean isHunter() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER;
   }

   public boolean isBuilder() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.BUILDER;
   }

   public boolean isAlchemist() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.ALCHEMIST;
   }

   public boolean isScout() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.SCOUT;
   }

   public boolean isMiner() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.MINER;
   }

   public boolean isCarpenter() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.CARPENTER;
   }

   public boolean isLogger() {
      return this.isCarpenter() || this.isCivilian();
   }

   public boolean isWorkStance() {
      return this.getCommandStance() == AbstractTribalEntity.CommandStance.WORK;
   }

   public void setKoboldRole(KoboldRole role) {
      this.setProfession(role != null ? role.toProfession() : AbstractTribalEntity.KoboldProfession.NONE);
   }

   public KoboldRole getKoboldRole() {
      return KoboldRole.fromProfession(this.getProfession());
   }

   public boolean hasAxe() {
      if (!this.getMainHandItem().is(ItemTags.AXES) && !this.getOffhandItem().is(ItemTags.AXES)) {
         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            if (this.inventory.getItem(i).is(ItemTags.AXES)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public boolean hasShovel() {
      if (!this.getMainHandItem().is(ItemTags.SHOVELS) && !this.getOffhandItem().is(ItemTags.SHOVELS)) {
         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            if (this.inventory.getItem(i).is(ItemTags.SHOVELS)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public boolean hasHoe() {
      return this.hasHoeInInventory();
   }

   public int countItemInInventory(Item item) {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(item)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public int countPlanksInInventory() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.PLANKS)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public int countLogsInInventory() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.LOGS)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public boolean consumePlank(int count) {
      int remaining = count;

      for (int i = 0; i < this.inventory.getContainerSize() && remaining > 0; i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.PLANKS)) {
            int toShrink = Math.min(stack.getCount(), remaining);
            stack.shrink(toShrink);
            remaining -= toShrink;
         }
      }

      return remaining == 0;
   }

   public boolean consumeLog(int count) {
      int remaining = count;

      for (int i = 0; i < this.inventory.getContainerSize() && remaining > 0; i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.LOGS)) {
            int toShrink = Math.min(stack.getCount(), remaining);
            stack.shrink(toShrink);
            remaining -= toShrink;
         }
      }

      return remaining == 0;
   }

   public boolean hasInInventory(Item item, int count) {
      return this.countItemInInventory(item) >= count;
   }

   public boolean hasInInventory(Item item) {
      return this.hasItemInInventory(item);
   }

   public boolean consumeItemFromInventory(Item item, int count) {
      return this.consumeItem(item, count);
   }

   public boolean isPatrolSquadLeader() {
      return this.isAnyQueen() ? true : this.patrolSquadIndexInGroup == 0 || this.getUUID().equals(this.patrolSquadLeaderUUID);
   }

   public UUID getPatrolSquadLeaderUUID() {
      return this.patrolSquadLeaderUUID;
   }

   public AbstractTribalEntity getPatrolSquadLeaderEntity() {
      if (this.isPatrolSquadLeader()) {
         return this;
      }

      Level var2;
      if (this.patrolSquadLeaderUUID != null && (var2 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var2;
         if (serverLevel.getEntity(this.patrolSquadLeaderUUID) instanceof AbstractTribalEntity k && k.isAlive() && k.isDefender()) {
            return k;
         }
      }

      return null;
   }

   public int getPatrolSquadId() {
      return this.patrolSquadId;
   }

   public int getPatrolSquadTotalGroups() {
      return this.patrolSquadTotalGroups;
   }

   public int getPatrolSquadIndexInGroup() {
      return this.patrolSquadIndexInGroup;
   }

   public int getPatrolSquadSize() {
      return this.patrolSquadSize;
   }

   public boolean isInspectingSentry() {
      return this.isInspectingSentry;
   }

   public void setInspectingSentry(boolean inspecting) {
      this.isInspectingSentry = inspecting;
   }

   public void updatePatrolSquad() {
      if ((this.isDefender() || this.isAnyQueen()) && !this.level().isClientSide()) {
         List<AbstractTribalEntity> defenders = this.level()
            .getEntitiesOfClass(
               AbstractTribalEntity.class,
               this.getBoundingBox().inflate(48.0, 16.0, 48.0),
               kx -> kx.isAlive() && (kx.isDefender() || kx.isAnyQueen()) && Objects.equals(kx.getTribeName(), this.getTribeName())
            );
         if (defenders.isEmpty()) {
            this.patrolSquadLeaderUUID = this.getUUID();
            this.patrolSquadId = 0;
            this.patrolSquadTotalGroups = 1;
            this.patrolSquadIndexInGroup = 0;
            this.patrolSquadSize = 1;
         } else {
            defenders.sort(Comparator.comparing(Entity::getUUID));
            List<AbstractTribalEntity> guards = new ArrayList<>();
            List<AbstractTribalEntity> rangedOrMagic = new ArrayList<>();
            AbstractTribalEntity queenMember = null;

            for (AbstractTribalEntity d : defenders) {
               if (d.isAnyQueen()) {
                  queenMember = d;
               } else if (d.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD) {
                  guards.add(d);
               } else if (d.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT
                  || d.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS) {
                  rangedOrMagic.add(d);
               }
            }

            int totalDefenders = defenders.size();
            int k = Math.max(1, totalDefenders / 2);

            while (k > 1 && (totalDefenders + k - 1) / k > 4) {
               k++;
            }

            while (k > 1 && totalDefenders / k < 2) {
               k--;
            }

            List<List<AbstractTribalEntity>> squads = new ArrayList<>(k);

            for (int i = 0; i < k; i++) {
               squads.add(new ArrayList<>());
            }

            if (queenMember != null) {
               squads.get(0).add(queenMember);
            }

            for (int i = 0; i < guards.size(); i++) {
               squads.get(i % k).add(guards.get(i));
            }

            for (int j = 0; j < rangedOrMagic.size(); j++) {
               int targetSquad = (k - 1 - j % k) % k;
               squads.get(targetSquad).add(rangedOrMagic.get(j));
            }

            for (int s = 0; s < k; s++) {
               List<AbstractTribalEntity> squad = squads.get(s);
               squad.sort(
                  (a, b) -> {
                     if (a.isAnyQueen() && !b.isAnyQueen()) {
                        return -1;
                     } else if (!a.isAnyQueen() && b.isAnyQueen()) {
                        return 1;
                     } else if (a.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD
                        && b.getProfession() != AbstractTribalEntity.KoboldProfession.GUARD) {
                        return -1;
                     } else {
                        return a.getProfession() != AbstractTribalEntity.KoboldProfession.GUARD
                              && b.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD
                           ? 1
                           : a.getUUID().compareTo(b.getUUID());
                     }
                  }
               );

               for (int idx = 0; idx < squad.size(); idx++) {
                  AbstractTribalEntity member = squad.get(idx);
                  if (member.getUUID().equals(this.getUUID())) {
                     this.patrolSquadId = s;
                     this.patrolSquadTotalGroups = k;
                     this.patrolSquadIndexInGroup = idx;
                     this.patrolSquadSize = squad.size();
                     this.patrolSquadLeaderUUID = squad.isEmpty() ? this.getUUID() : squad.get(0).getUUID();
                     return;
                  }
               }
            }

            this.patrolSquadLeaderUUID = this.getUUID();
            this.patrolSquadId = 0;
            this.patrolSquadTotalGroups = 1;
            this.patrolSquadIndexInGroup = 0;
            this.patrolSquadSize = 1;
         }
      } else {
         this.patrolSquadLeaderUUID = null;
         this.patrolSquadId = 0;
         this.patrolSquadTotalGroups = 1;
         this.patrolSquadIndexInGroup = 0;
         this.patrolSquadSize = 1;
      }
   }

   public boolean isQueen() {
      return (Boolean)this.entityData.get(DATA_IS_QUEEN);
   }

   public void setQueen(boolean queen) {
      this.entityData.set(DATA_IS_QUEEN, queen);
      if (queen) {
         this.setPersistenceRequired();
      }
   }

   public boolean isSubdita() {
      return !this.isAnyQueen();
   }

   public boolean isAnyQueen() {
      return this.isQueen() || this.isSurvivorQueen();
   }

   public boolean isReincarnating() {
      return (Boolean)this.entityData.get(DATA_IS_REINCARNATING);
   }

   public void setReincarnating(boolean val) {
      this.entityData.set(DATA_IS_REINCARNATING, val);
   }

   public void startQueenReincarnation(String soulName, String soulTribe, ServerPlayer player) {
      this.startQueenReincarnation("Reina", soulName, soulTribe, player);
   }

   public void startQueenReincarnation(String soulRank, String soulName, String soulTribe, ServerPlayer player) {
      if (this.isSleeping()) {
         this.stopSleeping();
      }

      this.setReincarnating(true);
      this.reincarnationTicksRemaining = 200;
      this.pendingReincarnatedQueenRank = (soulRank != null && !soulRank.isEmpty()) ? soulRank : "Reina";
      this.pendingReincarnatedQueenName = soulName;
      this.reincarnationInitiatorPlayerUUID = player.getUUID();
      this.setTribeName(soulTribe);
      this.setOwnerUUID(player.getUUID());
      this.setRebel(false);
      this.setInPowerStruggle(false);
      this.setSurvivorQueen(false);
      this.setTarget(null);
      this.getNavigation().stop();
      this.unequipHands();
      Level var5;
      if ((var5 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var5;
         sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.2, this.getZ(), 30, 0.4, 0.5, 0.4, 0.08);
         sl.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 20, 0.3, 0.4, 0.3, 0.04);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.NEUTRAL, 1.0F, 1.0F);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 1.0F, 0.8F);
      }
   }

   private static int getTierLevelFromQueenRank(@Nullable String rank) {
      if (rank == null) return 1;
      return switch (rank) {
         case "Emperatriz" -> 4;
         case "Gran Reina" -> 3;
         case "Reina" -> 2;
         default -> 1;
      };
   }

   private static boolean isDefaultQueenRankTitle(@Nullable String name) {
      if (name == null || name.isEmpty()) return false;
      return name.startsWith("Princesa")
         || name.startsWith("Reina")
         || name.startsWith("Gran Reina")
         || name.startsWith("Emperatriz");
   }

   public void finishQueenReincarnation() {
      this.setReincarnating(false);
      this.reincarnationTicksRemaining = 0;
      this.setQueen(true);
      this.setSurvivorQueen(false);
      this.setRebel(false);
      this.setInPowerStruggle(false);
      this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
      this.setPersistenceRequired();
      int soulTier = getTierLevelFromQueenRank(this.pendingReincarnatedQueenRank);
      int currentTier = (Integer)this.entityData.get(DATA_VILLAGE_TIER);
      if (soulTier > currentTier) {
         this.entityData.set(DATA_VILLAGE_TIER, soulTier);
      }
      if (this.pendingReincarnatedQueenName != null && !this.pendingReincarnatedQueenName.isEmpty() && !isDefaultQueenRankTitle(this.pendingReincarnatedQueenName)) {
         this.setCustomGivenName(this.pendingReincarnatedQueenName);
      }

      this.updateRulerCustomName();
      this.unequipHands();
      this.purgeWeaponsAndToolsForMagicUser();
      Level var2;
      if ((var2 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var2;
         sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 50, 0.5, 0.6, 0.5, 0.15);
         sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.4, 0.5, 0.4, 0.08);
         sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
         sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
      }

      if (this.reincarnationInitiatorPlayerUUID != null) {
         Player player = this.level().getPlayerByUUID(this.reincarnationInitiatorPlayerUUID);
         if (player != null) {
            String givenName = this.getCustomGivenName();
            MutableComponent rebornLabel = givenName.isEmpty()
               ? this.getQueenRankComponent()
               : Component.translatable("queen_soul.newcolleaguemod.rank_and_name", this.getQueenRankComponent(), givenName);
            player.sendSystemMessage(
               Component.translatable("message.newcolleaguemod.reincarnation.finished_prefix")
                  .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD})
                  .append(
                     Component.translatable("message.newcolleaguemod.reincarnation.finished_body", rebornLabel, this.getTribeName())
                        .withStyle(ChatFormatting.YELLOW)
                  )
            );
         }
      }
   }

   public void renameTribe(ServerPlayer player, String newTribeName) {
      if (this.isAnyQueen() && this.isOwnedBy(player)) {
         String oldTribeName = this.getTribeName();
         this.setTribeName(newTribeName);
         this.updateRulerCustomName();
         player.getPersistentData().putString("PlayerOwnedTribe", newTribeName);
         Level var5;
         if ((var5 = this.level()) instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel)var5;
            List<AbstractTribalEntity> members = serverLevel.getEntitiesOfClass(
               AbstractTribalEntity.class,
               this.getBoundingBox().inflate(128.0),
               k -> k != this && k.isAlive() && (oldTribeName.isEmpty() ? k.isOwnedBy(player) : oldTribeName.equals(k.getTribeName()) || k.isOwnedBy(player))
            );
            List<AbstractTribalEntity> agitatedRebels = new ArrayList<>();

            for (AbstractTribalEntity member : members) {
               member.setTribeName(newTribeName);
               member.updateRulerCustomName();
               member.setPersistenceRequired();
               if (member.isRebel()) {
                  agitatedRebels.add(member);
               } else {
                  serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, member.getX(), member.getY() + 1.2, member.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
               }
            }

            serverLevel.sendParticles(ParticleTypes.FIREWORK, this.getX(), this.getY() + 1.5, this.getZ(), 25, 0.4, 0.5, 0.4, 0.1);
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.1F);
            if (!agitatedRebels.isEmpty()) {
               this.setReprimandCooldown(0);
               this.setForcedReprimandTarget(agitatedRebels.get(0));

               for (AbstractTribalEntity rebel : agitatedRebels) {
                  rebel.setTarget(player);
                  rebel.equipForCombat(true);
                  rebel.setReprimandedCooldown(0);
                  serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER, rebel.getX(), rebel.getY() + 1.2, rebel.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
                  serverLevel.playSound(null, rebel.getX(), rebel.getY(), rebel.getZ(), ModSounds.KOBOLD_DENY.get(), SoundSource.NEUTRAL, 1.0F, 0.9F);
                  MutableComponent rebelNameComp = rebel.getCustomGivenName().isEmpty()
                     ? Component.translatable("entity_name.newcolleaguemod.rebel_role", rebel.getProfession().getDisplayNameComponent())
                     : Component.literal(rebel.getCustomGivenName() + " [").append(Component.translatable("entity_name.newcolleaguemod.rebel_role", rebel.getProfession().getDisplayNameComponent())).append("]");
                  player.sendSystemMessage(
                     Component.literal("<").append(rebelNameComp).append("> ")
                        .withStyle(ChatFormatting.RED)
                        .append(
                           Component.translatable("message.newcolleaguemod.rename_tribe.rebel_protest", oldTribeName)
                              .withStyle(new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.ITALIC})
                        )
                  );
               }

               Component queenWarningSpeaker = this.getQueenSpeakerComponent();
               player.sendSystemMessage(
                  queenWarningSpeaker.copy()
                     .append(
                        Component.translatable("message.newcolleaguemod.rename_tribe.queen_rebuke")
                           .withStyle(new ChatFormatting[]{ChatFormatting.YELLOW, ChatFormatting.BOLD})
                     )
               );
            }
         }

         Component speaker = this.getQueenSpeakerComponent();
         player.sendSystemMessage(
            speaker.copy()
               .append(
                  Component.translatable(
                     "message.newcolleaguemod.rename_tribe.announced",
                     Component.literal(newTribeName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                  ).withStyle(ChatFormatting.GREEN)
               )
         );
      }
   }

   public boolean isApproachingBaculo() {
      return this.isApproachingBaculo;
   }

   public void setApproachingBaculo(boolean approaching) {
      this.isApproachingBaculo = approaching;
   }

   public boolean isStaringAtBaculo() {
      return this.isStaringAtBaculo;
   }

   public void setStaringAtBaculo(boolean staring) {
      this.isStaringAtBaculo = staring;
   }

   public static boolean isHoldingBaculo(LivingEntity entity) {
      return entity == null ? false : entity.getMainHandItem().is((Item)ModItems.BACULO.get()) || entity.getOffhandItem().is((Item)ModItems.BACULO.get());
   }

   public boolean isReveringBaculoHolder(Player player) {
      if (player == null || !player.isAlive() || player.isSpectator()) {
         return false;
      } else if (!isHoldingBaculo(player)) {
         return false;
      } else if (this.isInPlayerDuelWith(player)) {
         return false;
      } else {
         return this.isRebel() ? false : this.getLastHurtByMob() != player || this.tickCount - this.getLastHurtByMobTimestamp() >= 100;
      }
   }

   public @Nullable UUID getOwnerUUID() {
      String s = (String)this.entityData.get(DATA_OWNER_UUID);
      if (s != null && !s.isEmpty()) {
         try {
            return UUID.fromString(s);
         } catch (IllegalArgumentException e) {
            return null;
         }
      } else {
         return null;
      }
   }

   public void setOwnerUUID(@Nullable UUID ownerUUID) {
      this.entityData.set(DATA_OWNER_UUID, ownerUUID != null ? ownerUUID.toString() : "");
      if (ownerUUID != null) {
         this.setPersistenceRequired();
      }
   }

   public @Nullable AbstractTribalEntity getTribeQueen() {
      String myTribe = this.getTribeName();
      UUID myOwner = this.getOwnerUUID();
      List<AbstractTribalEntity> queens = this.level()
         .getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(128.0),
            k -> k != this
               && k.isAnyQueen()
               && k.isAlive()
               && (!myTribe.isEmpty() && myTribe.equals(k.getTribeName()) || myOwner != null && myOwner.equals(k.getOwnerUUID()))
         );
      if (!queens.isEmpty()) {
         AbstractTribalEntity q = queens.get(0);
         if (myTribe.isEmpty() && !q.getTribeName().isEmpty()) {
            this.setTribeName(q.getTribeName());
         }

         return q;
      } else {
         return null;
      }
   }

   public @Nullable AbstractTribalEntity getTribeQueen(ServerLevel level) {
      return this.getTribeQueen();
   }

   public boolean isOwned() {
      if (this.isRebel()) {
         return false;
      }

      if (!((String)this.entityData.get(DATA_OWNER_UUID)).isEmpty()) {
         return true;
      }

      Level var2;
      if (this.hasTribe() && (var2 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var2;
         AbstractTribalEntity queen = this.getTribeQueen(serverLevel);
         if (queen != null && queen != this && queen.isOwned()) {
            this.setOwnerUUID(queen.getOwnerUUID());
            return true;
         }
      }

      return false;
   }

   public boolean isOwnedBy(LivingEntity entity) {
      if (entity == null) {
         return false;
      }

      if (this.isRebel()) {
         return false;
      }

      UUID owner = this.getOwnerUUID();
      if (owner != null && owner.equals(entity.getUUID())) {
         return true;
      }

      Level var4;
      if (this.hasTribe() && (var4 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var4;
         AbstractTribalEntity queen = this.getTribeQueen(serverLevel);
         if (queen != null && queen != this) {
            UUID queenOwner = queen.getOwnerUUID();
            if (queenOwner != null && queenOwner.equals(entity.getUUID())) {
               this.setOwnerUUID(entity.getUUID());
               return true;
            }
         }
      }

      return false;
   }

   public @Nullable Player getOwner() {
      UUID uuid = this.getOwnerUUID();
      Level var3;
      if (uuid == null && this.hasTribe() && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         AbstractTribalEntity queen = this.getTribeQueen(serverLevel);
         if (queen != null && queen != this) {
            uuid = queen.getOwnerUUID();
            if (uuid != null) {
               this.setOwnerUUID(uuid);
            }
         }
      }

      return uuid == null ? null : this.level().getPlayerByUUID(uuid);
   }

   public boolean removeWhenFarAway(double distanceToClosestPlayer) {
      return false;
   }

   public boolean requiresCustomPersistence() {
      return true;
   }

   public boolean isInPlayerDuel() {
      return this.playerDuelTargetUUID != null;
   }

   public boolean isInPlayerDuelWith(Player player) {
      return player != null && player.getUUID().equals(this.playerDuelTargetUUID);
   }

   public @Nullable UUID getPlayerDuelTargetUUID() {
      return this.playerDuelTargetUUID;
   }

   public @Nullable Player getPlayerDuelTarget() {
      return this.playerDuelTargetUUID == null ? null : this.level().getPlayerByUUID(this.playerDuelTargetUUID);
   }

   public void setPlayerDuelTargetUUID(@Nullable UUID targetUUID) {
      this.playerDuelTargetUUID = targetUUID;
      if (targetUUID == null) {
         this.duelArenaCenter = null;
      }
   }

   public @Nullable Vec3 getDuelArenaCenter() {
      if (!this.isInQueenDuel() && !this.isInPlayerDuel()) {
         this.duelArenaCenter = null;
         return null;
      }

      if (this.duelArenaCenter == null) {
         LivingEntity var2;
         if (this.isInQueenDuel() && (var2 = this.getTarget()) instanceof AbstractTribalEntity) {
            AbstractTribalEntity rival = (AbstractTribalEntity)var2;
            Vec3 rivalCenter = rival.duelArenaCenter;
            if (rivalCenter != null) {
               this.duelArenaCenter = rivalCenter;
            } else {
               Vec3 midpoint = this.position().add(rival.position()).scale(0.5);
               this.duelArenaCenter = midpoint;
               rival.duelArenaCenter = midpoint;
            }
         } else if (this.isInPlayerDuel()) {
            Player p = this.getPlayerDuelTarget();
            if (p != null) {
               this.duelArenaCenter = this.position().add(p.position()).scale(0.5);
            } else {
               this.duelArenaCenter = this.position();
            }
         }
      }

      return this.duelArenaCenter;
   }

   public void setDuelArenaCenter(@Nullable Vec3 center) {
      this.duelArenaCenter = center;
   }

   public double getDuelArenaBarrierRadius() {
      Vec3 center = this.getDuelArenaCenter();
      if (center == null) {
         return 5.5;
      }

      Entity other = (Entity)(this.isInPlayerDuel() ? this.getPlayerDuelTarget() : this.getTarget());
      double specRadius = getDuelSpectatorRadius(this.level(), center, this, other);
      return Math.max(4.5, specRadius - 0.75);
   }

   public static @Nullable AbstractTribalEntity getActivePlayerDuelQueen(Player player) {
      Level var2;
      if (player != null && (var2 = player.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var2;
         List<AbstractTribalEntity> queens = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class, player.getBoundingBox().inflate(48.0), q -> q.isAnyQueen() && q.isAlive() && q.isInPlayerDuelWith(player)
         );
         return queens.isEmpty() ? null : queens.get(0);
      } else {
         return null;
      }
   }

   public boolean isSpectatingDuel() {
      return !this.isAnyQueen() && !this.isRebel() && !this.isInPowerStruggle() && this.isAlive()
         ? (Boolean)this.entityData.get(DATA_IS_SPECTATING_DUEL)
         : false;
   }

   public void setSpectatingDuel(boolean spectating) {
      this.entityData.set(DATA_IS_SPECTATING_DUEL, spectating);
   }

   public void triggerActionAnimation() {
   }

   public void triggerHiPlayerAnimation() {
   }

   public void triggerEatAnimation() {
   }

   public boolean isPacifistRouteChosen() {
      return this.pacifistRouteChosen;
   }

   public void setPacifistRouteChosen(boolean chosen) {
      this.pacifistRouteChosen = chosen;
   }

   public void setTradingPlayer(@Nullable Player player) {
      this.tradingPlayer = player;
   }

   public @Nullable Player getTradingPlayer() {
      return this.tradingPlayer;
   }

   public MerchantOffers getOffers() {
      if (this.pacifistOffers == null) {
         this.pacifistOffers = this.createPacifistOffers();
      } else {
         for (MerchantOffer offer : this.pacifistOffers) {
            if (offer.getResult().is(Items.GOLD_NUGGET)) {
               this.pacifistOffers = this.createPacifistOffers();
               break;
            }
         }
      }

      return this.pacifistOffers;
   }

   public void overrideOffers(MerchantOffers offers) {
      this.pacifistOffers = offers;
   }

   public void notifyTrade(MerchantOffer offer) {
      offer.increaseUses();
      this.ambientSoundTime = -this.getAmbientSoundInterval();
      this.playSound(this.getNotifyTradeSound(), this.getSoundVolume(), this.getVoicePitch());
      this.completedPacifistTrades++;
      if (this.tradingPlayer instanceof ServerPlayer serverPlayer) {
         serverPlayer.giveExperienceLevels(5);
         serverPlayer.playSound(SoundEvents.PLAYER_LEVELUP, 0.8F, 1.2F);
         int completed = this.countCompletedOffers();
         int total = this.getOffers().size();
         if (serverPlayer.containerMenu != null && serverPlayer.containerMenu.containerId != 0) {
            if (serverPlayer.containerMenu instanceof MerchantMenu mm) {
               mm.setXp(this.getVillagerXp());
               mm.setMerchantLevel(1);
               mm.setOffers(this.getOffers());
            }

            serverPlayer.sendMerchantOffers(
               serverPlayer.containerMenu.containerId, this.getOffers(), 1, this.getVillagerXp(), this.showProgressBar(), this.canRestock()
            );
         }

         Level var7;
         if ((var7 = this.level()) instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel)var7;
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 10, 0.4, 0.4, 0.4, 0.05);
            serverLevel.sendParticles(
               ParticleTypes.TOTEM_OF_UNDYING, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 16, 0.35, 0.5, 0.35, 0.08
            );
         }

         Component speaker = this.getQueenSpeakerComponent();
         if (completed < total) {
            int percent = (int)Math.round(completed * 100.0 / Math.max(1, total));
            Component progressMsg = Component.translatable("message.newcolleaguemod.pacifist.tribute_progress", percent, completed, total)
               .withStyle(ChatFormatting.GREEN);
            serverPlayer.sendSystemMessage(speaker.copy().append(progressMsg));
         } else {
            serverPlayer.sendSystemMessage(
               speaker.copy().append(Component.translatable("message.newcolleaguemod.pacifist.final_tribute").withStyle(ChatFormatting.GREEN))
            );
            this.resolvePlayerPacifistVictory(serverPlayer);
         }
      }
   }

   @Override
   protected @Nullable SoundEvent getAmbientSound() {
      if (this.isSleeping() || this.isDownedQueen() || this.isReincarnating()) {
         return null;
      }
      return ModSounds.KOBOLD_IDLE.get();
   }

   @Override
   public int getAmbientSoundInterval() {
      return 140;
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource damageSource) {
      return ModSounds.KOBOLD_HURT.get();
   }

   @Override
   protected SoundEvent getDeathSound() {
      return ModSounds.KOBOLD_DEATH.get();
   }

   @Override
   public void notifyTradeUpdated(ItemStack stack) {
      if (!this.level().isClientSide() && this.ambientSoundTime > -this.getAmbientSoundInterval() + 20) {
         this.ambientSoundTime = -this.getAmbientSoundInterval();
         this.playSound(stack.isEmpty() ? ModSounds.KOBOLD_DENY.get() : ModSounds.KOBOLD_TRADE.get(), this.getSoundVolume(), this.getVoicePitch());
      }
   }

   public int getVillagerXp() {
      return this.countCompletedOffers();
   }

   public void overrideXp(int xp) {
   }

   public boolean showProgressBar() {
      return true;
   }

   @Override
   public SoundEvent getNotifyTradeSound() {
      return ModSounds.KOBOLD_TRADE.get();
   }

   public boolean canRestock() {
      return false;
   }

   public boolean isClientSide() {
      return this.level().isClientSide();
   }

   public boolean stillValid(Player player) {
      return this.isAlive() && this.distanceToSqr(player) <= 64.0;
   }

   public int countCompletedOffers() {
      if (this.pacifistOffers == null) {
         return 0;
      }

      int count = 0;

      for (MerchantOffer offer : this.pacifistOffers) {
         if (offer.getUses() >= offer.getMaxUses() || offer.isOutOfStock()) {
            count++;
         }
      }

      return count;
   }

   public boolean areAllPacifistOffersCompleted() {
      if (this.pacifistOffers != null && !this.pacifistOffers.isEmpty()) {
         for (MerchantOffer offer : this.pacifistOffers) {
            if (!offer.isOutOfStock() && offer.getUses() < offer.getMaxUses()) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public void resetPacifistTrades() {
      this.pacifistOffers = this.createPacifistOffers();
      this.completedPacifistTrades = 0;
   }

   public void resolvePlayerPacifistVictory(Player player) {
      Level var3;
      if (player != null && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel level = (ServerLevel)var3;
         if (!this.isOwnedBy(player)) {
            String primaryTribe = getPlayerPrimaryTribe(player);
            boolean isSecondaryTribe = !primaryTribe.isEmpty() && !primaryTribe.equals(this.getTribeName());
            if (isSecondaryTribe) {
               String oldTribe = this.getTribeName();
               MutableComponent oldQueenRankLowerComp = this.getQueenRankLowerComponent();
               this.setQueen(false);
               this.setSurvivorQueen(false);
               this.setProfession(AbstractTribalEntity.KoboldProfession.SORCERESS);
               this.setOwnerUUID(player.getUUID());
               this.setTribeName(primaryTribe);
               this.setRebel(false);
               this.setHealth(this.getMaxHealth());
               this.setPersistenceRequired();
               this.updateRulerCustomName();
               this.unequipHands();
               this.purgeWeaponsAndToolsForMagicUser();
               MutableComponent speakerName = this.getCustomGivenName().isEmpty()
                  ? AbstractTribalEntity.KoboldProfession.SORCERESS.getDisplayNameComponent()
                  : Component.literal(this.getCustomGivenName());
               Component speaker = Component.literal("<").append(speakerName).append("> ").withStyle(ChatFormatting.LIGHT_PURPLE);
               Component peacefulRulerMsg = Component.translatable("message.newcolleaguemod.pacifist.annex_quote", primaryTribe)
                  .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD});
               player.sendSystemMessage(speaker.copy().append(peacefulRulerMsg));
               level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 50, 0.8, 0.8, 0.8, 0.1);
               level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 25, 0.6, 0.6, 0.6, 0.1);
               level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
               level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
               annexTribeToPlayer(level, player, oldTribe, primaryTribe, this);
               player.sendSystemMessage(
                  Component.translatable("message.newcolleaguemod.pacifist.annex_completed", oldTribe, primaryTribe, oldQueenRankLowerComp)
                     .withStyle(new ChatFormatting[]{ChatFormatting.GREEN, ChatFormatting.BOLD})
               );
               int curLevel = player.getPersistentData().getInt("UnlockedBaculoLevel").orElse(1);
               if (curLevel < 7) {
                  BaculoItem.upgradePlayerStaff(player, curLevel + 1);
               }
            } else {
               player.getPersistentData().putString("PlayerOwnedTribe", this.getTribeName());
               this.setOwnerUUID(player.getUUID());
               this.setRebel(false);
               this.setProsperity(0);
               this.setHealth(this.getMaxHealth());
               this.setPersistenceRequired();
               this.updateRulerCustomName();
               Component speaker = this.getQueenSpeakerComponent();
               Component peacefulRulerMsg = Component.translatable("message.newcolleaguemod.pacifist.alliance_quote")
                  .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD});
               player.sendSystemMessage(speaker.copy().append(peacefulRulerMsg));
               level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 50, 0.8, 0.8, 0.8, 0.1);
               level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 25, 0.6, 0.6, 0.6, 0.1);
               level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
               level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
               String tribeName = this.getTribeName();
               List<AbstractTribalEntity> subditas = level.getEntitiesOfClass(
                  AbstractTribalEntity.class,
                  this.getBoundingBox().inflate(128.0),
                  k -> !k.isAnyQueen() && k.isAlive() && (tribeName.isEmpty() || k.getTribeName().equals(tribeName))
               );
               int loyalCount = 0;

               for (AbstractTribalEntity subdita : subditas) {
                  subdita.setOwnerUUID(player.getUUID());
                  subdita.setRebel(false);
                  subdita.setProfessionTier(1);
                  subdita.setProfessionXP(0);
                  subdita.setPersistenceRequired();
                  subdita.setTarget(null);
                  subdita.unequipHands();
                  subdita.updateRulerCustomName();
                  level.sendParticles(ParticleTypes.HEART, subdita.getX(), subdita.getY() + 1.0, subdita.getZ(), 5, 0.3, 0.3, 0.3, 0.05);
                  loyalCount++;
               }

               player.sendSystemMessage(
                  Component.translatable("message.newcolleaguemod.pacifist.alliance_completed", loyalCount)
                     .withStyle(ChatFormatting.GREEN)
               );
               BaculoItem.upgradePlayerStaff(player, 2);
            }
         }
      }
   }

   public String getQueenRankTranslationKey() {
      int villageLevel = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;
      return switch (villageLevel) {
         case 2 -> "queen_rank.newcolleaguemod.queen";
         case 3 -> "queen_rank.newcolleaguemod.great_queen";
         case 4 -> "queen_rank.newcolleaguemod.empress";
         default -> "queen_rank.newcolleaguemod.princess";
      };
   }

   public MutableComponent getQueenRankComponent() {
      return Component.translatable(this.getQueenRankTranslationKey());
   }

   public MutableComponent getQueenRankLowerComponent() {
      return Component.translatable(this.getQueenRankTranslationKey() + ".lower");
   }

   public MutableComponent getTribeQueenRankComponent() {
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      return queen != null ? queen.getQueenRankComponent() : this.getQueenRankComponent();
   }

   public MutableComponent getTribeQueenRankLowerComponent() {
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      return queen != null ? queen.getQueenRankLowerComponent() : this.getQueenRankLowerComponent();
   }

   public MutableComponent getQueenTitleComponent() {
      MutableComponent rank = this.getQueenRankComponent();
      if (this.isSurvivorQueen()) {
         return this.hasTribe()
            ? Component.translatable("queen_title.newcolleaguemod.survivor_with_tribe", rank, this.getTribeName())
            : Component.translatable("queen_title.newcolleaguemod.survivor", rank);
      }
      return this.hasTribe()
         ? Component.translatable("queen_title.newcolleaguemod.with_tribe", rank, this.getTribeName())
         : rank;
   }

   public MutableComponent getQueenSpeakerComponent() {
      return Component.literal("<").append(this.getQueenTitleComponent()).append("> ").withStyle(ChatFormatting.GOLD);
   }

   public MutableComponent getDisplayNameWithTribeComponent() {
      if (this.isAnyQueen()) {
         return this.getQueenTitleComponent();
      }
      MutableComponent name = this.getProfession() == AbstractTribalEntity.KoboldProfession.NONE
         ? Component.literal("Kobold Girl")
         : this.getProfession().getDisplayNameComponent();
      if (this.hasTribe()) {
         return Component.translatable("entity_name.newcolleaguemod.with_tribe", name, this.getTribeName());
      }
      return name;
   }

   public String getQueenRankBase() {
      int villageLevel = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;

      return switch (villageLevel) {
         case 2 -> "Reina";
         case 3 -> "Gran Reina";
         case 4 -> "Emperatriz";
         default -> "Princesa";
      };
   }

   public String getTribeQueenRankBase() {
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      return queen != null ? queen.getQueenRankBase() : this.getQueenRankBase();
   }

   public String getTribeQueenRankLower() {
      return this.getTribeQueenRankBase().toLowerCase(Locale.ROOT);
   }

   public String getQueenTitle() {
      String rankBase = this.getQueenRankBase();
      String title = this.isSurvivorQueen() ? rankBase + " Sobreviviente" : rankBase;
      if (this.hasTribe()) {
         title = title + " (" + this.getTribeName() + ")";
      }

      return title;
   }

   public String getDisplayNameWithTribe() {
      String name = this.isAnyQueen() ? this.getQueenTitle() : this.getProfession().getDisplayName();
      if (name.isEmpty() || name.equals("Ninguna")) {
         name = "Kobold Girl";
      }

      if (!this.isAnyQueen() && this.hasTribe()) {
         name = name + " (" + this.getTribeName() + ")";
      }

      return name;
   }

   public String getTribeName() {
      return (String)this.entityData.get(DATA_TRIBE_NAME);
   }

   public void setTribeName(String tribeName) {
      this.entityData.set(DATA_TRIBE_NAME, tribeName != null ? tribeName : "");
   }

   public int getTribeVariant() {
      return (Integer)this.entityData.get(DATA_TRIBE_VARIANT);
   }

   public void setTribeVariant(int variant) {
      this.entityData.set(DATA_TRIBE_VARIANT, variant);
   }

   public KoboldTribeVariant getVariantType() {
      return KoboldTribeVariant.byId(this.getTribeVariant());
   }

   public void setVariantType(KoboldTribeVariant variant) {
      this.setTribeVariant(variant != null ? variant.getId() : 0);
   }

   public boolean hasTribe() {
      String tribe = this.getTribeName();
      return tribe != null && !tribe.isEmpty();
   }

   public boolean hasTribeWitnessedBaculo() {
      if (this.hasTribe() && WITNESSED_BACULO_TRIBES.contains(this.getTribeName())) {
         this.tribeWitnessedBaculo = true;
         return true;
      } else {
         return this.tribeWitnessedBaculo;
      }
   }

   public void markTribeWitnessedBaculo() {
      this.tribeWitnessedBaculo = true;
      if (this.hasTribe()) {
         WITNESSED_BACULO_TRIBES.add(this.getTribeName());
         Level var2;
         if ((var2 = this.level()) instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel)var2;

            for (AbstractTribalEntity mate : serverLevel.getEntitiesOfClass(
               AbstractTribalEntity.class, this.getBoundingBox().inflate(64.0), k -> Objects.equals(k.getTribeName(), this.getTribeName())
            )) {
               mate.tribeWitnessedBaculo = true;
            }
         }
      }
   }

   public int getBaculoStareCooldown() {
      return this.baculoStareCooldown;
   }

   public void setBaculoStareCooldown(int cooldown) {
      this.baculoStareCooldown = cooldown;
   }

   public boolean isRebel() {
      return (Boolean)this.entityData.get(DATA_IS_REBEL);
   }

   public void setRebel(boolean rebel) {
      this.entityData.set(DATA_IS_REBEL, rebel);
   }

   public boolean isPurging() {
      return (Boolean)this.entityData.get(DATA_IS_PURGING);
   }

   public void setPurging(boolean purging) {
      this.entityData.set(DATA_IS_PURGING, purging);
   }

   public boolean isInPowerStruggle() {
      return (Boolean)this.entityData.get(DATA_IS_IN_POWER_STRUGGLE);
   }

   public void setInPowerStruggle(boolean inPowerStruggle) {
      this.entityData.set(DATA_IS_IN_POWER_STRUGGLE, inPowerStruggle);
   }

   public boolean isSurvivorQueen() {
      return (Boolean)this.entityData.get(DATA_IS_SURVIVOR_QUEEN);
   }

   public void setSurvivorQueen(boolean survivorQueen) {
      this.entityData.set(DATA_IS_SURVIVOR_QUEEN, survivorQueen);
      if (survivorQueen) {
         this.setPersistenceRequired();
      }
   }

   public boolean isInQueenDuel() {
      return this.isAnyQueen() && this.hasTribe()
         ? this.getTarget() instanceof AbstractTribalEntity rival
            && rival.isAnyQueen()
            && rival.isAlive()
            && rival.hasTribe()
            && !this.getTribeName().equals(rival.getTribeName())
         : false;
   }

   public boolean canFightTribal(AbstractTribalEntity other) {
      if (other == null || !other.isAlive()) {
         return false;
      }

      if (this.isSpectatingDuel() || other.isSpectatingDuel()) {
         return false;
      }

      if (this.isInPowerStruggle() && other.isInPowerStruggle()) {
         return true;
      }

      if (this.isQueen() && other.isQueen()) {
         return this.hasTribe() && other.hasTribe() && !this.getTribeName().equals(other.getTribeName());
      }

      boolean thisIsQueen = this.isAnyQueen();
      boolean otherIsQueen = other.isAnyQueen();
      if (thisIsQueen && other.isRebel() || this.isRebel() && otherIsQueen) {
         AbstractTribalEntity queen = thisIsQueen ? this : other;
         AbstractTribalEntity rebel = thisIsQueen ? other : this;
         if (queen.isOwned() && (rebel.getTribeName().equals(queen.getTribeName()) || rebel.distanceToSqr(queen) <= 4096.0)) {
            return false;
         }

         if (!this.isOwned() && !other.isOwned()) {
            return true;
         }
      }

      if (this.isOwned() && !this.isAnyQueen() && other.isRebel() || this.isRebel() && other.isOwned() && !other.isAnyQueen()) {
         return false;
      }

      if (this.isRebel()) {
         if (other.isRebel()) {
            return false;
         } else {
            return other.isAnyQueen() && other.isOwned() ? false : !this.getTribeName().equals(other.getTribeName());
         }
      } else if (!other.isRebel()) {
         return false;
      } else {
         return this.isAnyQueen() && this.isOwned() ? false : !this.isRebel() && !this.isOwned();
      }
   }

   public int getFoodLevel() {
      return (Integer)this.entityData.get(DATA_FOOD_LEVEL);
   }

   public void setFoodLevel(int food) {
      this.entityData.set(DATA_FOOD_LEVEL, Math.clamp(food, 0, 20));
   }

   public float getSaturationLevel() {
      return (Float)this.entityData.get(DATA_SATURATION_LEVEL);
   }

   public void setSaturationLevel(float saturation) {
      this.entityData.set(DATA_SATURATION_LEVEL, Math.clamp(saturation, 0.0F, this.getFoodLevel()));
   }

   public boolean needsFood() {
      return this.getFoodLevel() < 20;
   }

   public boolean isEating() {
      return (Boolean)this.entityData.get(DATA_IS_EATING);
   }

   public void setIsEating(boolean eating) {
      this.entityData.set(DATA_IS_EATING, eating);
   }

   public int getEatCooldown() {
      return this.eatCooldown;
   }

   public boolean hasFoodInInventory() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.has(DataComponents.FOOD)) {
            return true;
         }
      }

      return false;
   }

   protected void customServerAiStep(ServerLevel level) {
      super.customServerAiStep(level);
      if (this.isDownedQueen()) {
         this.getNavigation().stop();
         this.setDeltaMovement(Vec3.ZERO);
         this.setTarget(null);
         this.unequipHands();
      } else if (this.isReincarnating()) {
         this.getNavigation().stop();
         this.setTarget(null);
         this.unequipHands();
         if (this.reincarnationTicksRemaining > 0) {
            this.reincarnationTicksRemaining--;
            level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.8, this.getZ(), 4, 0.25, 0.35, 0.25, 0.03);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.6, this.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
            if (this.random.nextFloat() < 0.25F) {
               level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 0.5, this.getZ(), 1, 0.1, 0.1, 0.1, 0.02);
            }

            if (this.reincarnationTicksRemaining % 30 == 0) {
               level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.NEUTRAL, 0.5F, 1.4F);
            }

            if (this.reincarnationTicksRemaining <= 0) {
               this.finishQueenReincarnation();
            }
         } else {
            this.finishQueenReincarnation();
         }
      } else {
         if (this.getTarget() != null && this.getTarget().isAlive()) {
            this.sleepCooldown = 100;
         } else if (this.sleepCooldown > 0) {
            this.sleepCooldown--;
         }

         if (this.reprimandCooldown > 0) {
            this.reprimandCooldown--;
         }

         if (this.reprimandedCooldown > 0) {
            this.reprimandedCooldown--;
         }

         if (this.baculoStareCooldown > 0) {
            this.baculoStareCooldown--;
         }

         this.tickPlayerGreeting(level);

         if (this.isAnyQueen()
            && !this.isOwned()
            && !this.isDownedQueen()
            && !this.isInPlayerDuel()
            && !this.isInQueenDuel()
            && this.tickCount % 20 == 0
            && this.level().getNearestPlayer(this, 9.0) instanceof ServerPlayer serverPlayer
            && !serverPlayer.isSpectator()
            && !serverPlayer.isCreative()
            && doesPlayerOwnAnyTribe(serverPlayer)) {
            long now = this.level().getGameTime();
            Long lastGreet = LAST_AURA_GREETING_TICK.get(serverPlayer.getUUID());
            if (lastGreet == null || now - lastGreet > 600L) {
               LAST_AURA_GREETING_TICK.put(serverPlayer.getUUID(), now);
               this.getLookControl().setLookAt(serverPlayer, 30.0F, 30.0F);
               this.setYBodyRot(this.getYHeadRot());
               Component speaker = this.getQueenSpeakerComponent();
               Component auraMsg = Component.translatable("message.newcolleaguemod.queen.aura_greeting")
                  .withStyle(new ChatFormatting[]{ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC});
               serverPlayer.sendSystemMessage(speaker.copy().append(auraMsg));
               level.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2, this.getZ(), 14, 0.4, 0.4, 0.4, 0.05);
               level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
               level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, SoundSource.NEUTRAL, 0.8F, 1.2F);
            }
         }

         if (this.playerDuelTargetUUID != null) {
            Player duelPlayer = this.level().getPlayerByUUID(this.playerDuelTargetUUID);
            if (duelPlayer == null || !duelPlayer.isAlive() || this.distanceToSqr(duelPlayer) > 2304.0) {
               if (duelPlayer != null && !duelPlayer.isAlive()) {
                  Component speaker = this.getQueenSpeakerComponent();
                  duelPlayer.sendSystemMessage(
                     speaker.copy()
                        .append(
                           Component.translatable("message.newcolleaguemod.duel.player_defeated")
                              .withStyle(ChatFormatting.RED)
                        )
                  );
               }

               this.playerDuelTargetUUID = null;
               this.duelArenaCenter = null;
               this.setTarget(null);
               this.unequipHands();
               this.heal(10.0F);
            }
         }

         if (this.isAnyQueen() && (this.isInQueenDuel() || this.isInPlayerDuel())) {
            Vec3 arenaCenter = this.getDuelArenaCenter();
            if (arenaCenter != null) {
               double barrierRadius = this.getDuelArenaBarrierRadius();
               if (this.tickCount % 2 == 0) {
                  boolean isPrimaryDuelEntity = true;
                  LivingEntity var42;
                  if (this.isInQueenDuel() && (var42 = this.getTarget()) instanceof AbstractTribalEntity) {
                     AbstractTribalEntity rivalQueen = (AbstractTribalEntity)var42;
                     if (this.getId() > rivalQueen.getId()) {
                        isPrimaryDuelEntity = false;
                     }
                  }

                  if (isPrimaryDuelEntity) {
                     this.spawnDuelPerimeterEffects(level, arenaCenter, barrierRadius);
                  }
               }

               double dx = this.getX() - arenaCenter.x;
               double dz = this.getZ() - arenaCenter.z;
               double horizDist = Math.sqrt(dx * dx + dz * dz);
               if (horizDist > barrierRadius && horizDist > 1.0E-4) {
                  double nx = dx / horizDist;
                  double nz = dz / horizDist;
                  double clampedX = arenaCenter.x + nx * barrierRadius;
                  double clampedZ = arenaCenter.z + nz * barrierRadius;
                  this.setPos(clampedX, this.getY(), clampedZ);
                  Vec3 vel = this.getDeltaMovement();
                  double outwardSpeed = vel.x * nx + vel.z * nz;
                  if (outwardSpeed > 0.0) {
                     this.setDeltaMovement(vel.x - outwardSpeed * nx, vel.y, vel.z - outwardSpeed * nz);
                  }

                  if (this.tickCount % 4 == 0) {
                     level.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 0.8, this.getZ(), 6, 0.2, 0.3, 0.2, 0.05);
                     level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 0.5, this.getZ(), 4, 0.15, 0.2, 0.15, 0.02);
                  }

                  if (this.tickCount % 12 == 0) {
                     level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.45F, 1.6F);
                  }
               }

               if (this.isInPlayerDuel()) {
                  Player duelPlayer = this.getPlayerDuelTarget();
                  if (duelPlayer != null && duelPlayer.isAlive() && duelPlayer.level() == this.level()) {
                     double pdx = duelPlayer.getX() - arenaCenter.x;
                     double pdz = duelPlayer.getZ() - arenaCenter.z;
                     double pDist = Math.sqrt(pdx * pdx + pdz * pdz);
                     if (pDist > barrierRadius && pDist > 1.0E-4) {
                        double pnx = pdx / pDist;
                        double pnz = pdz / pDist;
                        double pClampedX = arenaCenter.x + pnx * barrierRadius;
                        double pClampedZ = arenaCenter.z + pnz * barrierRadius;
                        duelPlayer.teleportTo(pClampedX, duelPlayer.getY(), pClampedZ);
                        Vec3 pVel = duelPlayer.getDeltaMovement();
                        double pOutward = pVel.x * pnx + pVel.z * pnz;
                        if (pOutward > 0.0) {
                           duelPlayer.setDeltaMovement(pVel.x - pOutward * pnx, pVel.y, pVel.z - pOutward * pnz);
                           duelPlayer.syncVelocity = true;
                        }

                        if (this.tickCount % 4 == 0) {
                           level.sendParticles(
                              ParticleTypes.ENCHANTED_HIT, duelPlayer.getX(), duelPlayer.getY() + 1.0, duelPlayer.getZ(), 8, 0.25, 0.4, 0.25, 0.05
                           );
                           level.sendParticles(ParticleTypes.WITCH, duelPlayer.getX(), duelPlayer.getY() + 0.5, duelPlayer.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
                        }

                        if (this.tickCount % 12 == 0) {
                           level.playSound(
                              null, duelPlayer.getX(), duelPlayer.getY(), duelPlayer.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.5F, 1.5F
                           );
                           duelPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.duel.cannot_leave_circle")
                                 .withStyle(new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.BOLD})
                           );
                        }
                     }
                  }
               }
            }
         }

         if (this.isSleeping()) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.getSleepingPos().isPresent()) {
               BlockPos bedPos = (BlockPos)this.getSleepingPos().get();
               double targetX = bedPos.getX() + 0.5;
               double targetY = bedPos.getY() + 0.6875;
               double targetZ = bedPos.getZ() + 0.5;
               if (this.distanceToSqr(targetX, targetY, targetZ) > 0.001) {
                  this.setPos(targetX, targetY, targetZ);
               }
            }
         }

         if (!this.isMagicUser()) {
            if (this.isThreatened()) {
               if (!isWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (this.getProfession() != AbstractTribalEntity.KoboldProfession.VIGILANT
                  && !isRangedWeapon(this.getMainHandItem())
                  && this.getOffhandItem().isEmpty()
                  && this.hasShieldInInventory()) {
                  this.equipShieldFromInventory();
               }
            } else if (this.isHunting()) {
               if (!isWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!this.getOffhandItem().isEmpty()) {
                  this.unequipShield();
               }
            } else if (this.isHarvesting) {
               if (this.hasHoeInInventory()) {
                  if (!isHoe(this.getMainHandItem())) {
                     this.equipHoeForHarvesting();
                  }
               } else if (!this.getMainHandItem().isEmpty()) {
                  this.unequipWeapon();
               }

               if (!this.getOffhandItem().isEmpty()) {
                  this.unequipShield();
               }
            } else if (this.isWorkScheduleTime()) {
               if (this.tickCount % 20 == 0 || this.getMainHandItem().isEmpty()) {
                  this.autoEquipForWorkOrDefense();
               }
            } else if ((this.isSleeping() || this.isSleepTime()) && (!this.getMainHandItem().isEmpty() || !this.getOffhandItem().isEmpty())) {
               this.unequipHands();
            }
         } else {
            if (!this.getMainHandItem().isEmpty() || !this.getOffhandItem().isEmpty()) {
               this.unequipHands();
            }

            if (this.tickCount % 20 == 0) {
               this.purgeWeaponsAndToolsForMagicUser();
            }
         }

         this.tickQueenDeathAndPowerStruggle(level);
         this.tickHunger(level);
         this.tickBedBehavior(level);
         if (this.isSpectatingDuel()) {
            this.clearFire();
         }

         if (this.tickCount % 20 == 0) {
            this.tryCraftBread();
            this.tryCraftAlchemySupplies();
            this.autoEquipArmor();
         }
      }
   }

   protected void tickPlayerGreeting(ServerLevel level) {
      if (this.greetingStareCooldown > 0) {
         this.greetingStareCooldown--;
      }

      if (!this.isAlive()
         || this.isRebel()
         || this.isSleeping()
         || this.isDownedQueen()
         || this.isInQueenDuel()
         || this.isInPlayerDuel()
         || this.isSpectatingDuel()
         || !this.isOwned()
         || !(this.getOwner() instanceof ServerPlayer sp)
         || !sp.isAlive()
         || sp.isSpectator()) {
         this.eyeContactGreetingTicks = 0;
         this.greetingStareTicks = 0;
         return;
      }

      long clockTime = level.getDefaultClockTime();
      if (clockTime <= 0L && level.getLevelData() != null) {
         clockTime = level.getLevelData().getGameTime();
      }
      long currentDay = clockTime / 24000L;
      if (currentDay <= this.lastGreetedDay) {
         this.eyeContactGreetingTicks = 0;
         this.greetingStareTicks = 0;
         return;
      }

      if (this.greetingStareCooldown > 0) {
         this.eyeContactGreetingTicks = 0;
         return;
      }

      double distSq = this.distanceToSqr(sp);
      if (distSq > 36.0D || !this.hasLineOfSight(sp)) {
         this.eyeContactGreetingTicks = 0;
         this.greetingStareTicks = 0;
         return;
      }

      // 1. Mirar fijamente al jugador (la cabeza y el torso se orientan hacia Ã©l)
      this.getLookControl().setLookAt(sp.getX(), sp.getEyeY(), sp.getZ(), 30.0F, 30.0F);
      this.greetingStareTicks++;

      if (distSq <= 16.0D && !this.isThreatened() && this.getTarget() == null) {
         this.getNavigation().stop();
         this.setYBodyRot(this.getYHeadRot());
      }

      if (this.greetingStareTicks > 100) {
         this.greetingStareTicks = 0;
         this.eyeContactGreetingTicks = 0;
         this.greetingStareCooldown = 200;
         return;
      }

      // 2. Confirmar contacto visual mutuo
      if (this.hasMutualEyeContactWith(sp)) {
         this.eyeContactGreetingTicks++;
         if (this.eyeContactGreetingTicks >= 4) {
            this.lastGreetedDay = currentDay;
            this.eyeContactGreetingTicks = 0;
            this.greetingStareTicks = 0;
            this.greetingStareCooldown = 0;

            this.triggerHiPlayerAnimation();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 5, 0.25, 0.25, 0.25, 0.02);
            this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 0.7F, 1.3F);
         }
      } else {
         if (this.eyeContactGreetingTicks > 0) {
            this.eyeContactGreetingTicks--;
         }
      }
   }

   public boolean hasMutualEyeContactWith(ServerPlayer player) {
      if (!this.hasLineOfSight(player)) {
         return false;
      }

      Vec3 playerEye = player.getEyePosition();
      Vec3 koboldEye = this.getEyePosition();
      Vec3 playerToKobold = koboldEye.subtract(playerEye);
      double dist = playerToKobold.length();
      if (dist < 0.1D) {
         return true;
      }

      Vec3 playerToKoboldDir = playerToKobold.normalize();
      Vec3 playerLook = player.getViewVector(1.0F).normalize();

      double playerDot = playerLook.dot(playerToKoboldDir);
      if (playerDot < 0.78D) {
         return false;
      }

      Vec3 koboldToPlayerDir = playerToKoboldDir.reverse();
      Vec3 koboldHeadLook = this.getHeadLookVector();
      double koboldDot = koboldHeadLook.dot(koboldToPlayerDir);

      return koboldDot > 0.70D;
   }

   public Vec3 getHeadLookVector() {
      float f = this.getXRot() * (float) (Math.PI / 180.0);
      float f1 = -this.getYHeadRot() * (float) (Math.PI / 180.0);
      float f2 = Mth.cos(f1);
      float f3 = Mth.sin(f1);
      float f4 = Mth.cos(f);
      float f5 = Mth.sin(f);
      return new Vec3((double)(f3 * f4), (double)(-f5), (double)(f2 * f4)).normalize();
   }

   private void spawnDuelPerimeterEffects(ServerLevel level, Vec3 center, double radius) {
      double rotation = this.tickCount * 0.03 % (Math.PI * 2);
      int points = 36;

      for (int i = 0; i < points; i++) {
         double angle = rotation + (Math.PI * 2) * i / points;
         double px = center.x + Math.cos(angle) * radius;
         double pz = center.z + Math.sin(angle) * radius;
         double py = findPerimeterGroundY(level, px, center.y, pz);
         level.sendParticles(ParticleTypes.ENCHANT, px, py + 0.25, pz, 1, 0.0, 0.12, 0.0, 0.45);
         if (i % 2 == 0) {
            level.sendParticles(ParticleTypes.WITCH, px, py + 0.1, pz, 1, 0.02, 0.04, 0.02, 0.01);
         } else {
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, px, py + 0.35, pz, 1, 0.02, 0.05, 0.02, 0.02);
         }

         if (i % 9 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, px, py + 0.2, pz, 1, 0.0, 0.05, 0.0, 0.02);
         }
      }

      if (this.tickCount % 40 == 0) {
         level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.35F, 1.8F);
      }
   }

   public static double findPerimeterGroundY(Level level, double x, double approxY, double z) {
      MutableBlockPos mpos = new MutableBlockPos(x, approxY + 2.0, z);

      for (int dy = 2; dy >= -4; dy--) {
         mpos.setY((int)Math.floor(approxY + dy));
         if (com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(mpos))
               && !com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(mpos.above()))) {
            return mpos.getY() + 1.0;
         }
      }

      return approxY;
   }

   public static BlockPos getBedHeadPos(Level level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.getBlock() instanceof BedBlock) {
         if (state.getValue(BedBlock.PART) == BedPart.FOOT) {
            Direction facing = (Direction)state.getValue(BedBlock.FACING);
            return pos.relative(facing);
         } else {
            return pos;
         }
      } else {
         return null;
      }
   }

   public BlockPos getAssignedBedPos() {
      return this.assignedBedPos;
   }

   public boolean hasAssignedBed() {
      return this.assignedBedPos != null;
   }

   public boolean isAssignedBedValid() {
      if (this.assignedBedPos == null) {
         return false;
      }

      if (!this.level().isLoaded(this.assignedBedPos)) {
         return true;
      }

      BlockState state = this.level().getBlockState(this.assignedBedPos);
      return state.getBlock() instanceof BedBlock;
   }

   public boolean isDuskSunsetTime() {
      int t = this.getTimeOfDay();
      return t >= 12000 && t < 13800;
   }

   public boolean isSleepTime() {
      if (this.isDefender()) {
         return this.isDuskSunsetTime();
      }

      if (!this.isAnyQueen()) {
         return this.level().isThundering() || BedRule.CAN_SLEEP_WHEN_DARK.canSleep(this.level());
      }

      int t = this.getTimeOfDay();
      return t >= 21000 && t < 24000 || this.level().isThundering() && (t >= 21000 || t < 500);
   }

   public int getTimeOfDay() {
      long time = this.level().getDefaultClockTime();
      if (time == 0L) {
         time = this.level().getOverworldClockTime();
      }

      if (time == 0L && this.level().getLevelData() != null) {
         time = this.level().getLevelData().getGameTime();
      }

      long dayTime = time % 24000L;
      if (dayTime < 0L) {
         dayTime += 24000L;
      }

      return (int)dayTime;
   }

   public boolean isNightTime() {
      int t = this.getTimeOfDay();
      return t >= 13000 && t <= 23000;
   }

   public boolean isMorningWorkTime() {
      int t = this.getTimeOfDay();
      return t >= 1000 && t < 7000;
   }

   public boolean isCookingAndCraftingTime() {
      int t = this.getTimeOfDay();
      return t >= 7000 && t < 9500;
   }

   public boolean isStorageAndOrganizationTime() {
      int t = this.getTimeOfDay();
      return t >= 9500 && t < 12000;
   }

   public boolean isWorkScheduleTime() {
      if (this.isSleeping()) {
         return false;
      }

      if (this.isDefender()) {
         return !this.isDuskSunsetTime();
      }

      if (this.isAnyQueen()) {
         return !this.isSleepTime();
      }

      int t = this.getTimeOfDay();
      return t >= 0 && t < 12000;
   }

   public static boolean isBedSideStandable(Level level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.getBlock() instanceof BedBlock) {
         return false;
      } else {
         BlockPos below = pos.below();
         BlockState belowState = level.getBlockState(below);
         if (belowState.getBlock() instanceof BedBlock) {
            return false;
         } else if (!belowState.isFaceSturdy(level, below, Direction.UP) && !belowState.isSolid()) {
            return false;
         } else {
            return !com.newcolleague.mod.NewColleagueMod.blocksMotion(state) && !com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(pos.above()))
               ? !level.getFluidState(pos).is(FluidTags.LAVA) && !level.getFluidState(pos).is(FluidTags.WATER)
               : false;
         }
      }
   }

   public BlockPos findBedStandPosition(BlockPos headPos) {
      BlockState state = this.level().getBlockState(headPos);
      if (!(state.getBlock() instanceof BedBlock)) {
         return null;
      }

      Direction facing = (Direction)state.getValue(BedBlock.FACING);
      BlockPos footPos = headPos.relative(facing.getOpposite());
      Direction clockWise = facing.getClockWise();
      Direction counterClockWise = facing.getCounterClockWise();
      Direction opposite = facing.getOpposite();
      BlockPos[] candidates = new BlockPos[]{
         headPos.relative(clockWise),
         headPos.relative(counterClockWise),
         footPos.relative(clockWise),
         footPos.relative(counterClockWise),
         footPos.relative(opposite),
         headPos.relative(facing)
      };
      BlockPos best = null;
      double bestDistSqr = Double.MAX_VALUE;
      BlockPos[] var15 = candidates;
      int var14 = candidates.length;

      for (int var13 = 0; var13 < var14; var13++) {
         BlockPos candidate = var15[var13];
         if (isBedSideStandable(this.level(), candidate)) {
            double d = this.distanceToSqr(Vec3.atBottomCenterOf(candidate));
            if (d < bestDistSqr) {
               bestDistSqr = d;
               best = candidate;
            }
         }
      }

      return best;
   }

   public void setAssignedBed(BlockPos bedHeadPos) {
      if (this.assignedBedPos != null && !this.assignedBedPos.equals(bedHeadPos)) {
         CLAIMED_BEDS.remove(this.assignedBedPos);
      }

      this.assignedBedPos = bedHeadPos;
      if (bedHeadPos != null) {
         CLAIMED_BEDS.put(bedHeadPos, this.getUUID());
         this.setHomeTo(bedHeadPos, 100);
         Level var3;
         if ((var3 = this.level()) instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel)var3;
            serverLevel.sendParticles(
               ParticleTypes.HAPPY_VILLAGER, bedHeadPos.getX() + 0.5, bedHeadPos.getY() + 0.6, bedHeadPos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.05
            );
         }

         if (this.assignedArmorStandUUID == null) {
            ArmorStand stand = this.findNearestUnclaimedArmorStand(8.0);
            if (stand != null) {
               this.setAssignedArmorStand(stand);
            }
         }
      }
   }

   public void clearAssignedBed() {
      if (this.assignedBedPos != null) {
         CLAIMED_BEDS.remove(this.assignedBedPos);
         this.assignedBedPos = null;
      }

      this.clearHome();
      if (this.isSleeping()) {
         this.stopSleeping();
      }

      if (!this.doesAssignedArmorStandHaveArmor()) {
         this.clearAssignedArmorStand();
      }
   }

   public UUID getAssignedArmorStandUUID() {
      return this.assignedArmorStandUUID;
   }

   public boolean hasAssignedArmorStand() {
      return this.assignedArmorStandUUID != null;
   }

   public ArmorStand getAssignedArmorStandEntity() {
      Level var2;
      if (this.assignedArmorStandUUID != null && (var2 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var2;
         Entity entity = serverLevel.getEntity(this.assignedArmorStandUUID);
         if (entity instanceof ArmorStand stand && stand.isAlive()) {
            return stand;
         } else {
            if (entity != null) {
               this.clearAssignedArmorStand();
            }

            return null;
         }
      } else {
         return null;
      }
   }

   public void setAssignedArmorStand(ArmorStand stand) {
      if (this.assignedArmorStandUUID != null && (stand == null || !this.assignedArmorStandUUID.equals(stand.getUUID()))) {
         CLAIMED_ARMOR_STANDS.remove(this.assignedArmorStandUUID);
      }

      if (stand != null) {
         this.assignedArmorStandUUID = stand.getUUID();
         CLAIMED_ARMOR_STANDS.put(stand.getUUID(), this.getUUID());
         Level var3;
         if ((var3 = this.level()) instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel)var3;
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, stand.getX(), stand.getY() + 1.2, stand.getZ(), 5, 0.2, 0.2, 0.2, 0.05);
         }
      } else {
         this.assignedArmorStandUUID = null;
      }
   }

   public void clearAssignedArmorStand() {
      if (this.assignedArmorStandUUID != null) {
         CLAIMED_ARMOR_STANDS.remove(this.assignedArmorStandUUID);
         this.assignedArmorStandUUID = null;
      }
   }

   public boolean isArmorStandClaimedByOther(ArmorStand stand) {
      if (stand != null && stand.isAlive()) {
         UUID claimedBy = CLAIMED_ARMOR_STANDS.get(stand.getUUID());
         if (claimedBy != null && !claimedBy.equals(this.getUUID())) {
            return true;
         }

         for (AbstractTribalEntity k : this.level()
            .getEntitiesOfClass(AbstractTribalEntity.class, stand.getBoundingBox().inflate(64.0), kx -> kx != this && kx.isAlive())) {
            if (stand.getUUID().equals(k.assignedArmorStandUUID)) {
               CLAIMED_ARMOR_STANDS.put(stand.getUUID(), k.getUUID());
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public ArmorStand findNearestUnclaimedArmorStand(double range) {
      Level var4;
      if ((var4 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var4;
         if (this.hasAssignedBed()) {
            AABB bedBox = new AABB(this.assignedBedPos).inflate(8.0, 4.0, 8.0);
            List<ArmorStand> nearBed = serverLevel.getEntitiesOfClass(
               ArmorStand.class, bedBox, stand -> stand.isAlive() && !this.isArmorStandClaimedByOther(stand)
            );
            if (!nearBed.isEmpty()) {
               nearBed.sort(Comparator.comparingDouble(s -> s.distanceToSqr(Vec3.atCenterOf(this.assignedBedPos))));
               return nearBed.get(0);
            }
         }

         AABB box = this.getBoundingBox().inflate(range, 6.0, range);
         List<ArmorStand> stands = serverLevel.getEntitiesOfClass(ArmorStand.class, box, stand -> stand.isAlive() && !this.isArmorStandClaimedByOther(stand));
         if (stands.isEmpty()) {
            return null;
         }

         stands.sort(Comparator.comparingDouble(this::distanceToSqr));
         return stands.get(0);
      } else {
         return null;
      }
   }

   public boolean hasAnyArmorEquipped() {
      EquipmentSlot[] var4 = ARMOR_SLOTS;
      int var3 = ARMOR_SLOTS.length;

      for (int var2 = 0; var2 < var3; var2++) {
         EquipmentSlot slot = var4[var2];
         if (!this.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public boolean doesAssignedArmorStandHaveArmor() {
      ArmorStand stand = this.getAssignedArmorStandEntity();
      if (stand != null) {
         EquipmentSlot[] var5 = ARMOR_SLOTS;
         int var4 = ARMOR_SLOTS.length;

         for (int var3 = 0; var3 < var4; var3++) {
            EquipmentSlot slot = var5[var3];
            if (!stand.getItemBySlot(slot).isEmpty()) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean isNeedsArmorRetrieval() {
      return this.needsArmorRetrieval;
   }

   public void setNeedsArmorRetrieval(boolean needs) {
      this.needsArmorRetrieval = needs;
   }

   public boolean isBedClaimedByOther(BlockPos bedHeadPos) {
      if (bedHeadPos == null) {
         return true;
      }

      UUID claimedBy = CLAIMED_BEDS.get(bedHeadPos);
      if (claimedBy != null && !claimedBy.equals(this.getUUID())) {
         return true;
      }

      for (AbstractTribalEntity k : this.level()
         .getEntitiesOfClass(AbstractTribalEntity.class, new AABB(bedHeadPos).inflate(32.0, 8.0, 32.0), kx -> kx != this && kx.isAlive())) {
         if (bedHeadPos.equals(k.getAssignedBedPos())) {
            CLAIMED_BEDS.put(bedHeadPos, k.getUUID());
            return true;
         }
      }

      return false;
   }

   public BlockPos findNearestUnclaimedBed(int range) {
      BlockPos currentPos = this.blockPosition();
      BlockPos bestBed = null;
      double bestDistSqr = Double.MAX_VALUE;

      for (BlockPos testPos : BlockPos.betweenClosed(currentPos.offset(-range, -4, -range), currentPos.offset(range, 4, range))) {
         BlockState state = this.level().getBlockState(testPos);
         if (state.getBlock() instanceof BedBlock) {
            BlockPos headPos = getBedHeadPos(this.level(), testPos);
            if (headPos != null && !this.isBedClaimedByOther(headPos)) {
               BlockState headState = this.level().getBlockState(headPos);
               if (headState.hasProperty(BedBlock.OCCUPIED) && !(Boolean)headState.getValue(BedBlock.OCCUPIED)) {
                  double distSqr = this.distanceToSqr(Vec3.atCenterOf(headPos));
                  if (distSqr < bestDistSqr) {
                     bestDistSqr = distSqr;
                     bestBed = headPos.immutable();
                  }
               }
            }
         }
      }

      return bestBed;
   }

   private void tickBedBehavior(ServerLevel level) {
      boolean isSleepTimeNow = this.isSleepTime();
      if (this.wasSleepingTime && !isSleepTimeNow && this.hasAssignedBed() && this.distanceToSqr(Vec3.atCenterOf(this.assignedBedPos)) < 64.0) {
         this.needsMorningWalk = true;
      }

      this.wasSleepingTime = isSleepTimeNow;
      if (this.hasAssignedBed()) {
         double distSqr = this.distanceToSqr(Vec3.atCenterOf(this.assignedBedPos));
         if (this.assignedArmorStandUUID == null && this.tickCount % 40 == 0) {
            ArmorStand stand = this.findNearestUnclaimedArmorStand(8.0);
            if (stand != null) {
               this.setAssignedArmorStand(stand);
            }
         }

         if (distSqr > 90000.0) {
            this.clearAssignedBed();
            return;
         }

         if (this.tickCount % 40 == 0 && !this.isAssignedBedValid()) {
            this.clearAssignedBed();
            return;
         }

         if (distSqr > 10000.0 && this.getTarget() == null && !this.isSleeping() && (this.getNavigation().isDone() || this.tickCount % 40 == 0)) {
            this.getNavigation().moveTo(this.assignedBedPos.getX() + 0.5, this.assignedBedPos.getY(), this.assignedBedPos.getZ() + 0.5, 1.25);
         }
      } else if (this.tickCount % 40 == 0) {
         BlockPos unclaimed = this.findNearestUnclaimedBed(this.isSleepTime() ? 32 : 16);
         if (unclaimed != null) {
            this.setAssignedBed(unclaimed);
         }
      }
   }

   public void die(DamageSource damageSource) {
      super.die(damageSource);
      this.cancelEating();
      this.clearAssignedBed();
      this.clearAssignedArmorStand();
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         if (this.isQueen() && this.hasTribe()) {
            this.handleQueenDeath(serverLevel, damageSource);
         } else if (this.isInPowerStruggle()) {
            this.setInPowerStruggle(false);
            this.checkPowerStruggleWinner(serverLevel);
         }
      }
   }

   private void handleQueenDeath(ServerLevel level, DamageSource damageSource) {
      if (this.isMarkedForExecution()) {
         Player killerPlayer = null;
         Entity var23;
         if ((var23 = damageSource.getEntity()) instanceof Player) {
            Player p = (Player)var23;
            killerPlayer = p;
         } else {
            LivingEntity var25;
            if ((var25 = this.getLastHurtByMob()) instanceof Player) {
               Player p = (Player)var25;
               killerPlayer = p;
            } else {
               killerPlayer = level.getNearestPlayer(this, 32.0);
            }
         }

         if (killerPlayer != null) {
            String primaryTribe = getPlayerPrimaryTribe(killerPlayer);
            String oldTribe = this.getTribeName();
            String queenRank = this.getQueenRankBase();
            String queenName = this.getCustomGivenName();
            QueenSoulTracker.spawnSoul(killerPlayer, queenRank, queenName, oldTribe, this.position().add(0.0, 1.0, 0.0));
            annexTribeToPlayer(level, killerPlayer, oldTribe, primaryTribe, this);
            killerPlayer.sendSystemMessage(
               Component.translatable("message.newcolleaguemod.queen.executed_annexed", this.getQueenRankComponent(), oldTribe, primaryTribe)
                  .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD})
            );
         }
      } else {
         AbstractTribalEntity winningQueen;
         label194: {
            winningQueen = null;
            LivingEntity var5;
            if ((var5 = this.getTarget()) instanceof AbstractTribalEntity) {
               AbstractTribalEntity rival = (AbstractTribalEntity)var5;
               if (rival.isQueen() && rival.isAlive() && !rival.getTribeName().equals(this.getTribeName())) {
                  winningQueen = rival;
                  break label194;
               }
            }

            Entity var7;
            if ((var7 = damageSource.getEntity()) instanceof AbstractTribalEntity) {
               AbstractTribalEntity attacker = (AbstractTribalEntity)var7;
               if (attacker.isQueen() && attacker.isAlive() && !attacker.getTribeName().equals(this.getTribeName())) {
                  winningQueen = attacker;
                  break label194;
               }
            }

            List<AbstractTribalEntity> nearbyQueens = level.getEntitiesOfClass(
               AbstractTribalEntity.class,
               this.getBoundingBox().inflate(32.0),
               q -> q != this && q.isQueen() && q.isAlive() && q.hasTribe() && !q.getTribeName().equals(this.getTribeName())
            );
            if (!nearbyQueens.isEmpty()) {
               winningQueen = nearbyQueens.get(0);
            }
         }

         if (winningQueen != null) {
            this.resolveQueenDuelDefeat(level, winningQueen);
         } else {
            if (this.isOwned()) {
               UUID ownerUUID = this.getOwnerUUID();
               Player ownerPlayer = ownerUUID != null ? level.getPlayerByUUID(ownerUUID) : null;
               String queenRank = this.getQueenRankBase();
               String queenName = this.getCustomGivenName();
               String tribeName = this.getTribeName();
               if (ownerPlayer != null && ownerPlayer.isAlive()) {
                  QueenSoulTracker.spawnSoul(ownerPlayer, queenRank, queenName, tribeName, this.position().add(0.0, 1.0, 0.0));
               }

               LivingEntity killer;
               label197: {
                  killer = null;
                  Entity var36;
                  if ((var36 = damageSource.getEntity()) instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)var36;
                     if (le.isAlive() && !le.isSpectator()) {
                        killer = le;
                        break label197;
                     }
                  }

                  if (this.getLastHurtByMob() != null && this.getLastHurtByMob().isAlive() && !this.getLastHurtByMob().isSpectator()) {
                     killer = this.getLastHurtByMob();
                  } else if (this.getTarget() != null && this.getTarget().isAlive() && !this.getTarget().isSpectator()) {
                     killer = this.getTarget();
                  }
               }

               if (killer instanceof AbstractTribalEntity kg && this.getTribeName().equals(kg.getTribeName())) {
                  killer = null;
               }

               if (killer instanceof Player p && this.isOwnedBy(p)) {
                  killer = null;
               }

               if (killer != null && killer.isAlive()) {
                  for (AbstractTribalEntity candidate : level.getEntitiesOfClass(
                     AbstractTribalEntity.class,
                     this.getBoundingBox().inflate(48.0),
                     k -> k != this && k.isAlive() && !k.isQueen() && Objects.equals(k.getOwnerUUID(), ownerUUID)
                  )) {
                     if (candidate.isSleeping()) {
                        candidate.stopSleeping();
                     }

                     candidate.startAvengeQueen(killer, tribeName, this.position());
                  }
               }

               return;
            }

            LivingEntity killer;
            label199: {
               killer = null;
               Entity queenName;
               if ((queenName = damageSource.getEntity()) instanceof LivingEntity) {
                  LivingEntity le = (LivingEntity)queenName;
                  if (le.isAlive() && !le.isSpectator()) {
                     killer = le;
                     break label199;
                  }
               }

               if (this.getLastHurtByMob() != null && this.getLastHurtByMob().isAlive() && !this.getLastHurtByMob().isSpectator()) {
                  killer = this.getLastHurtByMob();
               } else if (this.getTarget() != null && this.getTarget().isAlive() && !this.getTarget().isSpectator()) {
                  killer = this.getTarget();
               }
            }

            if (killer instanceof AbstractTribalEntity kg && this.getTribeName().equals(kg.getTribeName())) {
               killer = null;
            }

            String tribeName = this.getTribeName();
            Vec3 center = this.position();
            List<AbstractTribalEntity> candidates = level.getEntitiesOfClass(
               AbstractTribalEntity.class,
               new AABB(center.x - 48.0, center.y - 24.0, center.z - 48.0, center.x + 48.0, center.y + 24.0, center.z + 48.0),
               k -> k != this && k.isAlive() && !k.isQueen() && (tribeName.equals(k.getTribeName()) || k.isRebel())
            );
            if (candidates.isEmpty()) {
               return;
            }

            if (killer != null && killer.isAlive()) {
               for (AbstractTribalEntity candidate : candidates) {
                  if (candidate.isSleeping()) {
                     candidate.stopSleeping();
                  }

                  candidate.startAvengeQueen(killer, tribeName, center);
               }
            } else {
               for (AbstractTribalEntity candidate : candidates) {
                  if (candidate.isSleeping()) {
                     candidate.stopSleeping();
                  }

                  candidate.startPendingPowerStruggle(tribeName, center, 100);
               }
            }
         }
      }
   }

   public void startAvengeQueen(LivingEntity killer, String tribeName, Vec3 center) {
      this.avengeQueenKillerUUID = killer.getUUID();
      this.pendingPowerStruggleTribe = tribeName;
      this.pendingPowerStruggleCenter = center;
      this.powerStruggleDelayTicks = -1;
      this.setInPowerStruggle(false);
      this.setTarget(killer);
      this.equipForCombat(true);
      Level var5;
      if ((var5 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var5;
         serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
         this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 0.8F);
      }
   }

   public void startPendingPowerStruggle(String tribeName, Vec3 center, int delayTicks) {
      this.avengeQueenKillerUUID = null;
      this.pendingPowerStruggleTribe = tribeName;
      this.pendingPowerStruggleCenter = center;
      this.powerStruggleDelayTicks = delayTicks;
      this.setInPowerStruggle(false);
      this.setTarget(null);
      this.equipForCombat(true);
   }

   public void tickQueenDeathAndPowerStruggle(ServerLevel level) {
      if (!this.isInPowerStruggle() && this.isAlive() && !this.isAnyQueen()) {
         if (this.avengeQueenKillerUUID == null) {
            if (this.powerStruggleDelayTicks > 0) {
               if (this.isOwned()) {
                  this.powerStruggleDelayTicks = 0;
                  this.pendingPowerStruggleTribe = null;
                  this.pendingPowerStruggleCenter = null;
                  return;
               }

               this.powerStruggleDelayTicks--;
               if (this.powerStruggleDelayTicks == 0) {
                  String tribe = this.pendingPowerStruggleTribe != null ? this.pendingPowerStruggleTribe : this.getTribeName();
                  Vec3 center = this.pendingPowerStruggleCenter != null ? this.pendingPowerStruggleCenter : this.position();
                  this.pendingPowerStruggleTribe = null;
                  this.pendingPowerStruggleCenter = null;
                  this.triggerTribalPowerStruggle(level, tribe, center);
               }
            }
         } else {
            Entity killerEntity = level.getEntity(this.avengeQueenKillerUUID);
            boolean killerNeutralized = killerEntity == null
               || !killerEntity.isAlive()
               || killerEntity.isRemoved()
               || this.distanceToSqr(killerEntity) > 4096.0;
            if (!killerNeutralized && killerEntity instanceof LivingEntity livingKiller) {
               if (this.getTarget() != livingKiller) {
                  this.setTarget(livingKiller);
                  this.equipForCombat(true);
               }
            } else {
               this.avengeQueenKillerUUID = null;
               this.setTarget(null);
               if (this.isOwned()) {
                  this.powerStruggleDelayTicks = 0;
                  this.pendingPowerStruggleTribe = null;
                  this.pendingPowerStruggleCenter = null;
                  level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                  level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
                  return;
               }

               this.powerStruggleDelayTicks = 100;
               level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
               level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
            }
         }
      }
   }

   public void triggerTribalPowerStruggle(ServerLevel level, String tribeName, Vec3 center) {
      if (tribeName != null && !tribeName.isEmpty() && !this.isOwned()) {
         List<AbstractTribalEntity> candidates = level.getEntitiesOfClass(
            AbstractTribalEntity.class,
            new AABB(center.x - 48.0, center.y - 24.0, center.z - 48.0, center.x + 48.0, center.y + 24.0, center.z + 48.0),
            k -> k != this && k.isAlive() && !k.isQueen() && (tribeName.equals(k.getTribeName()) || k.isRebel())
         );
         if (!candidates.isEmpty()) {
            if (candidates.size() == 1) {
               coronateSurvivorQueen(level, candidates.get(0), tribeName);
            } else {
               for (AbstractTribalEntity candidate : candidates) {
                  if (candidate.isSleeping()) {
                     candidate.stopSleeping();
                  }

                  candidate.avengeQueenKillerUUID = null;
                  candidate.powerStruggleDelayTicks = 0;
                  candidate.pendingPowerStruggleTribe = null;
                  candidate.pendingPowerStruggleCenter = null;
                  candidate.setInPowerStruggle(true);
                  candidate.setRebel(false);
                  candidate.setTribeName(tribeName);
                  candidate.setTarget(null);
                  candidate.equipForCombat(true);
                  level.sendParticles(ParticleTypes.ANGRY_VILLAGER, candidate.getX(), candidate.getY() + 1.2, candidate.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
                  level.playSound(null, candidate.getX(), candidate.getY(), candidate.getZ(), ModSounds.KOBOLD_DENY.get(), SoundSource.NEUTRAL, 1.0F, 0.8F);
               }
            }
         }
      }
   }

   private void checkPowerStruggleWinner(ServerLevel level) {
      String tribe = this.getTribeName();
      List<AbstractTribalEntity> remaining = level.getEntitiesOfClass(
         AbstractTribalEntity.class,
         this.getBoundingBox().inflate(64.0),
         k -> k != this && k.isAlive() && k.isInPowerStruggle() && (tribe.isEmpty() || k.getTribeName().equals(tribe))
      );
      if (remaining.size() == 1) {
         coronateSurvivorQueen(level, remaining.get(0), tribe);
      }
   }

   public static void coronateSurvivorQueen(ServerLevel level, AbstractTribalEntity winner, String tribeName) {
      if (winner != null && winner.isAlive()) {
         winner.setInPowerStruggle(false);
         winner.setRebel(false);
         winner.setQueen(true);
         winner.setSurvivorQueen(true);
         winner.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
         if (tribeName != null && !tribeName.isEmpty()) {
            winner.setTribeName(tribeName);
         }

         winner.setTarget(null);
         winner.heal(winner.getMaxHealth());
         winner.unequipHands();
         level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, winner.getX(), winner.getY() + 1.2, winner.getZ(), 40, 0.5, 0.5, 0.5, 0.2);
         level.sendParticles(ParticleTypes.HAPPY_VILLAGER, winner.getX(), winner.getY() + 1.5, winner.getZ(), 30, 0.6, 0.6, 0.6, 0.1);
         level.playSound(null, winner.getX(), winner.getY(), winner.getZ(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
         level.playSound(null, winner.getX(), winner.getY(), winner.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
      }
   }

   private void resolveQueenDuelDefeat(ServerLevel level, AbstractTribalEntity winningQueen) {
      if (winningQueen != null) {
         String winningTribe = winningQueen.getTribeName();
         String defeatedTribe = this.getTribeName();
         winningQueen.setTarget(null);
         winningQueen.setDuelArenaCenter(null);
         this.duelArenaCenter = null;
         winningQueen.clearFire();
         winningQueen.setHealth(winningQueen.getMaxHealth());
         winningQueen.heal(winningQueen.getMaxHealth());
         level.sendParticles(ParticleTypes.HEART, winningQueen.getX(), winningQueen.getY() + 1.2, winningQueen.getZ(), 16, 0.4, 0.5, 0.4, 0.05);
         level.sendParticles(ParticleTypes.HAPPY_VILLAGER, winningQueen.getX(), winningQueen.getY() + 1.5, winningQueen.getZ(), 30, 0.6, 0.6, 0.6, 0.1);
         level.playSound(null, winningQueen.getX(), winningQueen.getY(), winningQueen.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.0F);
         List<AbstractTribalEntity> defeatedSubditas = level.getEntitiesOfClass(
            AbstractTribalEntity.class, this.getBoundingBox().inflate(48.0), k -> !k.isQueen() && k.isAlive() && k.getTribeName().equals(defeatedTribe)
         );
         if (!defeatedSubditas.isEmpty()) {
            List<AbstractTribalEntity> shuffled = new ArrayList<>(defeatedSubditas);
            Collections.shuffle(shuffled, new Random(level.getRandom().nextLong()));
            int total = shuffled.size();
            int numRebels;
            if (total == 1) {
               numRebels = level.getRandom().nextFloat() < 0.3F ? 1 : 0;
            } else if (total <= 3) {
               numRebels = 1;
            } else {
               numRebels = Math.max(1, (int)Math.round(total * 0.25));
            }

            for (int i = 0; i < total; i++) {
               AbstractTribalEntity subdita = shuffled.get(i);
               if (i < numRebels) {
                  subdita.setRebel(true);
                  subdita.setTarget(winningQueen);
                  subdita.equipForCombat(true);
                  level.sendParticles(ParticleTypes.ANGRY_VILLAGER, subdita.getX(), subdita.getY() + 1.2, subdita.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
                  level.playSound(null, subdita.getX(), subdita.getY(), subdita.getZ(), ModSounds.KOBOLD_DENY.get(), SoundSource.NEUTRAL, 1.0F, 0.9F);
               } else {
                  subdita.setRebel(false);
                  subdita.setTribeName(winningTribe);
                  subdita.setTarget(null);
                  subdita.unequipHands();
                  level.sendParticles(ParticleTypes.HAPPY_VILLAGER, subdita.getX(), subdita.getY() + 1.2, subdita.getZ(), 15, 0.4, 0.4, 0.4, 0.05);
                  level.playSound(null, subdita.getX(), subdita.getY(), subdita.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 0.9F, 1.1F);
               }
            }
         }
      }
   }

   public static AbstractTribalEntity.QueenDuel getNearbyQueenDuel(Level level, Vec3 pos, double radius) {
      for (AbstractTribalEntity q1 : level.getEntitiesOfClass(
         AbstractTribalEntity.class,
         new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius),
         q -> q.isAnyQueen() && q.isAlive() && (q.isInQueenDuel() || q.isInPlayerDuel())
      )) {
         if (q1.isInPlayerDuel() && q1.getPlayerDuelTargetUUID() != null) {
            Player player = level.getPlayerByUUID(q1.getPlayerDuelTargetUUID());
            if (player != null && player.isAlive()) {
               return new AbstractTribalEntity.QueenDuel(q1, player);
            }
         } else {
            LivingEntity var8;
            if ((var8 = q1.getTarget()) instanceof AbstractTribalEntity) {
               AbstractTribalEntity q2 = (AbstractTribalEntity)var8;
               if (q2.isAnyQueen() && q2.isAlive() && q2.isInQueenDuel()) {
                  return new AbstractTribalEntity.QueenDuel(q1, q2);
               }
            }
         }
      }

      return null;
   }

   public static BlockPos findStandablePosNear(Level level, BlockPos basePos) {
      for (int dy = 0; dy <= 2; dy++) {
         int[] var6;
         int var5 = (var6 = new int[]{0, 1, -1}).length;

         for (int var4 = 0; var4 < var5; var4++) {
            int sign = var6[var4];
            BlockPos checkPos = basePos.above(dy * sign);
            if (!com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos))
               && !com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos.above()))
               && com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(checkPos.below()))) {
               return checkPos;
            }
         }
      }

      return basePos;
   }

   public static double getDuelSpectatorRadius(Level level, Vec3 center, @Nullable Entity entity1, @Nullable Entity entity2) {
      List<AbstractTribalEntity> spectators = level.getEntitiesOfClass(
         AbstractTribalEntity.class,
         new AABB(center.x - 24.0, center.y - 12.0, center.z - 24.0, center.x + 24.0, center.y + 12.0, center.z + 24.0),
         k -> !k.isQueen() && !k.isRebel() && k.isAlive() && (entity1 == null || k.hasLineOfSight(entity1) || entity2 != null && k.hasLineOfSight(entity2))
      );
      int total = Math.max(1, spectators.size());
      return 6.0 + Math.min(2.0, total * 0.15);
   }

   public @Nullable Vec3 findPosAwayFrom(Vec3 dangerPos, double distance) {
      Vec3 myPos = this.position();
      Vec3 awayDir = myPos.subtract(dangerPos);
      if (awayDir.lengthSqr() < 1.0E-4) {
         awayDir = new Vec3(this.getRandom().nextGaussian(), 0.0, this.getRandom().nextGaussian());
      }

      awayDir = awayDir.normalize();

      for (int i = 0; i < 8; i++) {
         double angle = (this.getRandom().nextDouble() - 0.5) * Math.PI * 0.5;
         double cos = Math.cos(angle);
         double sin = Math.sin(angle);
         double rx = awayDir.x * cos - awayDir.z * sin;
         double rz = awayDir.x * sin + awayDir.z * cos;
         double dist = distance * (0.8 + this.getRandom().nextDouble() * 0.4);
         double targetX = myPos.x + rx * dist;
         double targetZ = myPos.z + rz * dist;
         BlockPos ground = this.level().getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(targetX, myPos.y, targetZ));
         if (Math.abs(ground.getY() - myPos.y) <= 3.0 && !isNearDangerousDrop(this.level(), ground, 2) && !isNearHazard(this.level(), ground, 2)) {
            return Vec3.atBottomCenterOf(ground);
         }
      }

      return null;
   }

   public @Nullable Vec3 findPosAwayFromWithAnchor(Vec3 dangerPos, double distance, @Nullable Vec3 anchorPos, double maxDistFromAnchor) {
      if (anchorPos != null && !(maxDistFromAnchor <= 0.0)) {
         Vec3 myPos = this.position();
         double currentDistToDanger = myPos.distanceTo(dangerPos);
         double maxAnchorSq = maxDistFromAnchor * maxDistFromAnchor;
         Vec3 bestPos = null;
         double bestScore = Double.NEGATIVE_INFINITY;

         for (int i = 0; i < 16; i++) {
            double angle = i * (Math.PI / 8) + (this.getRandom().nextDouble() - 0.5) * (Math.PI / 16);
            double rx = Math.cos(angle);
            double rz = Math.sin(angle);
            double dist = distance * (0.8 + this.getRandom().nextDouble() * 0.4);
            double targetX = myPos.x + rx * dist;
            double targetZ = myPos.z + rz * dist;
            double dxAnchor = targetX - anchorPos.x;
            double dzAnchor = targetZ - anchorPos.z;
            if (!(dxAnchor * dxAnchor + dzAnchor * dzAnchor > maxAnchorSq)) {
               BlockPos ground = this.level().getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(targetX, myPos.y, targetZ));
               if (Math.abs(ground.getY() - myPos.y) <= 3.0 && !isNearDangerousDrop(this.level(), ground, 2) && !isNearHazard(this.level(), ground, 2)) {
                  Vec3 candidate = Vec3.atBottomCenterOf(ground);
                  double candDistToDanger = candidate.distanceTo(dangerPos);
                  double score = candDistToDanger * 10.0;
                  if (candDistToDanger <= currentDistToDanger) {
                     score -= 50.0;
                  }

                  double distToAnchor = Math.sqrt(dxAnchor * dxAnchor + dzAnchor * dzAnchor);
                  if (distToAnchor > maxDistFromAnchor - 2.0) {
                     score -= 15.0;
                  }

                  if (score > bestScore) {
                     bestScore = score;
                     bestPos = candidate;
                  }
               }
            }
         }

         if (bestPos != null) {
            return bestPos;
         }

         if (myPos.distanceTo(anchorPos) > 4.0) {
            Vec3 dirToAnchor = anchorPos.subtract(myPos).normalize();
            double targetX = myPos.x + dirToAnchor.x * Math.min(distance, 4.0);
            double targetZ = myPos.z + dirToAnchor.z * Math.min(distance, 4.0);
            BlockPos ground = this.level().getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(targetX, myPos.y, targetZ));
            if (Math.abs(ground.getY() - myPos.y) <= 3.0 && !isNearDangerousDrop(this.level(), ground, 2) && !isNearHazard(this.level(), ground, 2)) {
               return Vec3.atBottomCenterOf(ground);
            }
         }

         return null;
      } else {
         return this.findPosAwayFrom(dangerPos, distance);
      }
   }

   public void remove(RemovalReason reason) {
      super.remove(reason);
      if (reason.shouldDestroy()) {
         if (this.assignedBedPos != null) {
            CLAIMED_BEDS.remove(this.assignedBedPos);
         }

         if (this.assignedArmorStandUUID != null) {
            CLAIMED_ARMOR_STANDS.remove(this.assignedArmorStandUUID);
         }
      }
   }

   public static boolean isNearDangerousDrop(BlockGetter level, BlockPos pos, int radius) {
      BlockState currentBlock = level.getBlockState(pos);
      BlockState belowBlock = level.getBlockState(pos.below());
      if (!currentBlock.is(BlockTags.CLIMBABLE)
         && !belowBlock.is(BlockTags.CLIMBABLE)
         && !currentBlock.is(BlockTags.STAIRS)
         && !belowBlock.is(BlockTags.STAIRS)) {
         MutableBlockPos testPos = new MutableBlockPos();
         int originX = pos.getX();
         int originY = pos.getY();
         int originZ = pos.getZ();

         for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
               if (dx != 0 || dz != 0) {
                  int checkX = originX + dx;
                  int checkZ = originZ + dz;
                  testPos.set(checkX, originY, checkZ);
                  BlockState stateAtFeet = level.getBlockState(testPos);
                  if (!stateAtFeet.is(BlockTags.CLIMBABLE)
                     && !stateAtFeet.is(BlockTags.STAIRS)
                     && !stateAtFeet.is(BlockTags.FENCES)
                     && !stateAtFeet.is(BlockTags.WALLS)
                     && !stateAtFeet.is(BlockTags.FENCE_GATES)
                     && stateAtFeet.getCollisionShape(level, testPos).isEmpty()) {
                     testPos.set(checkX, originY - 1, checkZ);
                     BlockState stateY1 = level.getBlockState(testPos);
                     if (!stateY1.is(BlockTags.CLIMBABLE) && !stateY1.is(BlockTags.STAIRS)) {
                        boolean empty1 = stateY1.getCollisionShape(level, testPos).isEmpty();
                        testPos.set(checkX, originY - 2, checkZ);
                        BlockState stateY2 = level.getBlockState(testPos);
                        if (!stateY2.is(BlockTags.CLIMBABLE) && !stateY2.is(BlockTags.STAIRS)) {
                           boolean empty2 = stateY2.getCollisionShape(level, testPos).isEmpty();
                           testPos.set(checkX, originY - 3, checkZ);
                           BlockState stateY3 = level.getBlockState(testPos);
                           if (!stateY3.is(BlockTags.CLIMBABLE) && !stateY3.is(BlockTags.STAIRS)) {
                              boolean empty3 = stateY3.getCollisionShape(level, testPos).isEmpty();
                              if (empty1 && empty2 && empty3) {
                                 return true;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean isNearHazard(BlockGetter level, BlockPos pos, int radius) {
      MutableBlockPos testPos = new MutableBlockPos();
      int originX = pos.getX();
      int originY = pos.getY();
      int originZ = pos.getZ();

      for (int dx = -radius; dx <= radius; dx++) {
         for (int dy = -1; dy <= 2; dy++) {
            int dz = -radius;

            while (dz <= radius) {
               testPos.set(originX + dx, originY + dy, originZ + dz);
               BlockState state = level.getBlockState(testPos);
               if (!state.getFluidState().is(FluidTags.LAVA) && !state.is(Blocks.LAVA)) {
                  if (!state.is(Blocks.FIRE) && !state.is(Blocks.SOUL_FIRE) && !state.is(Blocks.CAMPFIRE) && !state.is(Blocks.SOUL_CAMPFIRE)) {
                     if (!state.is(Blocks.MAGMA_BLOCK)
                        && !state.is(Blocks.CACTUS)
                        && !state.is(Blocks.SWEET_BERRY_BUSH)
                        && !state.is(Blocks.WITHER_ROSE)
                        && !state.is(Blocks.POWDER_SNOW)
                        && !state.is(Blocks.POINTED_DRIPSTONE)) {
                        dz++;
                        continue;
                     }

                     return true;
                  }

                  return true;
               }

               return true;
            }
         }
      }

      return false;
   }

   public static boolean isDirtPath(BlockGetter level, BlockPos pos) {
      return level.getBlockState(pos).is(Blocks.DIRT_PATH) || level.getBlockState(pos.below()).is(Blocks.DIRT_PATH);
   }

   public boolean isStepSafe(BlockPos nextPos) {
      BlockState nextState = this.level().getBlockState(nextPos);
      BlockState belowState = this.level().getBlockState(nextPos.below());
      if (!nextState.is(BlockTags.CLIMBABLE) && !belowState.is(BlockTags.CLIMBABLE) && !nextState.is(BlockTags.STAIRS) && !belowState.is(BlockTags.STAIRS)) {
         if (isNearHazard(this.level(), nextPos, 1)) {
            return false;
         }

         if (isNearDangerousDrop(this.level(), nextPos, 1)) {
            return false;
         }

         if (nextState.isAir()) {
            for (int i = 1; i <= 3; i++) {
               BlockPos below = nextPos.below(i);
               BlockState state = this.level().getBlockState(below);
               if (state.is(BlockTags.CLIMBABLE) || state.is(BlockTags.STAIRS)) {
                  return true;
               }

               if (state.is(Blocks.LAVA) || i == 3 && state.isAir()) {
                  return false;
               }
            }
         }

         return true;
      } else {
         return true;
      }
   }

   @Override
   public void jumpFromGround() {
      BlockPos pos = this.blockPosition();
      if (this.onClimbable()
         || this.level().getBlockState(pos).is(BlockTags.CLIMBABLE)
         || this.level().getBlockState(pos.below()).is(BlockTags.CLIMBABLE)) {
         Double targetY = this.getNavigationTargetY();
         if (targetY == null || Math.abs(targetY - this.getY()) > 0.15D) {
            return;
         }
      }
      super.jumpFromGround();
   }

   public void travel(Vec3 travelVector) {
      if (this.isSleeping() || this.isReincarnating()) {
         this.setDeltaMovement(Vec3.ZERO);
         super.travel(Vec3.ZERO);
      } else if (this.level().isClientSide() || !this.isAlive() || !this.handleLadderTravel(travelVector)) {
         super.travel(travelVector);
      }
   }

   public void setManualTargetY(@Nullable Double y) {
      this.manualTargetY = y;
   }

   public @Nullable Double getManualTargetY() {
      return this.manualTargetY;
   }

   private @Nullable Vec3 findLadderExitTarget(BlockPos referencePos, int desiredY, Direction facing) {
      Path path = this.getNavigation().getPath();
      if (path != null && !path.isDone()) {
         int nextIdx = path.getNextNodeIndex();
         int limit = Math.min(nextIdx + 8, path.getNodeCount());
         for (int i = nextIdx; i < limit; i++) {
            Node n = path.getNode(i);
            if ((n.x != referencePos.getX() || n.z != referencePos.getZ()) && Math.abs(n.y - desiredY) <= 1) {
               return new Vec3(n.x + 0.5, n.y, n.z + 0.5);
            }
         }
      }

      if (this.getMoveControl().hasWanted()) {
         double wx = this.getMoveControl().getWantedX();
         double wz = this.getMoveControl().getWantedZ();
         if (Math.abs(wx - (referencePos.getX() + 0.5)) > 0.4 || Math.abs(wz - (referencePos.getZ() + 0.5)) > 0.4) {
            return new Vec3(wx, desiredY, wz);
         }
      }

      Direction[] dirs = new Direction[]{facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise(), facing};
      for (Direction d : dirs) {
         BlockPos check = new BlockPos(referencePos.getX() + d.getStepX(), desiredY, referencePos.getZ() + d.getStepZ());
         BlockState floor = this.level().getBlockState(check.below());
         BlockState feet = this.level().getBlockState(check);
         BlockState head = this.level().getBlockState(check.above());
         if (!floor.getCollisionShape(this.level(), check.below()).isEmpty()
            && !floor.is(BlockTags.CLIMBABLE)
            && feet.getCollisionShape(this.level(), check).isEmpty()
            && head.getCollisionShape(this.level(), check.above()).isEmpty()) {
            return new Vec3(check.getX() + 0.5, desiredY, check.getZ() + 0.5);
         }
      }

      return null;
   }

   private boolean handleLadderTravel(Vec3 travelVector) {
      BlockPos feetPos = this.blockPosition();
      BlockState feetState = this.level().getBlockState(feetPos);
      boolean onLadder = this.onClimbable() || feetState.is(BlockTags.CLIMBABLE);
      BlockPos belowPos = feetPos.below();
      BlockState belowPosState = this.level().getBlockState(belowPos);
      boolean ladderBelow = belowPosState.is(BlockTags.CLIMBABLE);
      if (!onLadder && !ladderBelow) {
         return false;
      }

      Double targetY = this.getNavigationTargetY();
      Direction facing = Direction.SOUTH;
      if (feetState.hasProperty(LadderBlock.FACING)) {
         facing = (Direction)feetState.getValue(LadderBlock.FACING);
      } else if (belowPosState.hasProperty(LadderBlock.FACING)) {
         facing = (Direction)belowPosState.getValue(LadderBlock.FACING);
      }

      // A) Sobre la abertura superior de la escalera (feet ya fuera de la escalera, escalera debajo)
      if (!onLadder && ladderBelow) {
         if (targetY != null && targetY < this.getY() - 0.15) {
            // Entrar al hueco de la escalera para descender completamente
            double targetX = belowPos.getX() + 0.5 + facing.getStepX() * 0.08;
            double targetZ = belowPos.getZ() + 0.5 + facing.getStepZ() * 0.08;
            double dx = Mth.clamp((targetX - this.getX()) * 0.55, -0.22, 0.22);
            double dz = Mth.clamp((targetZ - this.getZ()) * 0.55, -0.22, 0.22);
            this.setDeltaMovement(dx, -0.22, dz);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.resetFallDistance();
            return true;
         }

         // Si acaba de llegar arriba pero sigue suspendida sobre el hueco, avanzar horizontalmente al piso firme
         if (!this.onGround()) {
            Vec3 exitPos = this.findLadderExitTarget(feetPos, feetPos.getY(), facing);
            if (exitPos != null) {
               double edx = exitPos.x - this.getX();
               double edz = exitPos.z - this.getZ();
               double distH = Math.sqrt(edx * edx + edz * edz);
               if (distH > 0.03) {
                  this.setDeltaMovement(edx / distH * 0.22, 0.02, edz / distH * 0.22);
                  this.move(MoverType.SELF, this.getDeltaMovement());
                  this.resetFallDistance();
                  return true;
               }
            }
         }
         return false;
      }

      // B) Dentro de la columna de la escalera de mano
      this.resetFallDistance();
      // Centrar en el espacio libre de la celda [0.58 o 0.42] para que la hitbox de 0.75 no roce paredes ni el borde
      double targetX = feetPos.getX() + 0.5 + facing.getStepX() * 0.08;
      double targetZ = feetPos.getZ() + 0.5 + facing.getStepZ() * 0.08;
      double dx = Mth.clamp((targetX - this.getX()) * 0.5, -0.18, 0.18);
      double dz = Mth.clamp((targetZ - this.getZ()) * 0.5, -0.18, 0.18);

      // B1) Descender hacia el nivel objetivo
      if (targetY != null && targetY < this.getY() - 0.15) {
         boolean atSolidBottom = this.onGround() && !ladderBelow && this.getY() - feetPos.getY() < 0.08;
         if (!atSolidBottom) {
            this.setDeltaMovement(dx, -0.22, dz);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.resetFallDistance();
            return true;
         }
      }

      // B2) Ascender hacia el nivel objetivo
      if (targetY != null && targetY > this.getY() + 0.15) {
         boolean topRung = !this.level().getBlockState(feetPos.above()).is(BlockTags.CLIMBABLE);
         if (topRung && this.getY() >= feetPos.getY() + 0.9) {
            Vec3 exitPos = this.findLadderExitTarget(feetPos, feetPos.getY() + 1, facing);
            double toX = -facing.getStepX() * 0.22;
            double toZ = -facing.getStepZ() * 0.22;
            if (exitPos != null) {
               double edx = exitPos.x - this.getX();
               double edz = exitPos.z - this.getZ();
               double distH = Math.sqrt(edx * edx + edz * edz);
               if (distH > 0.03) {
                  toX = edx / distH * 0.22;
                  toZ = edz / distH * 0.22;
               }
            }
            this.setDeltaMovement(toX, 0.1, toZ);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.resetFallDistance();
            return true;
         } else {
            this.setDeltaMovement(dx, 0.22, dz);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.resetFallDistance();
            return true;
         }
      }

      // B3) Ya alcanzó la altura Y deseada (arriba o abajo): salir horizontalmente de la escalera sin rebotar
      Path activePath = this.getNavigation().getPath();
      boolean hasMoveGoal = (activePath != null && !activePath.isDone()) || this.getMoveControl().hasWanted();
      if (hasMoveGoal) {
         Vec3 exitPos = this.findLadderExitTarget(feetPos, feetPos.getY(), facing);
         if (exitPos != null) {
            double edx = exitPos.x - this.getX();
            double edz = exitPos.z - this.getZ();
            double distH = Math.sqrt(edx * edx + edz * edz);
            if (distH > 0.03) {
               double vy = this.onGround() ? 0.0 : -0.15;
               this.setDeltaMovement(edx / distH * 0.2, vy, edz / distH * 0.2);
               this.move(MoverType.SELF, this.getDeltaMovement());
               this.resetFallDistance();
               return true;
            }
         }
      }

      // Sin destino pendiente: si quedó suspendida en mitad de la escalera, descender hasta tocar suelo
      if (!this.onGround()) {
         this.setDeltaMovement(dx, -0.18, dz);
         this.move(MoverType.SELF, this.getDeltaMovement());
         this.resetFallDistance();
         return true;
      }

      return false;
   }

   public @Nullable Double getNavigationTargetY() {
      if (this.manualTargetY != null) {
         return this.manualTargetY;
      }

      Path path = this.getNavigation().getPath();
      if (path != null && !path.isDone()) {
         int nextIdx = path.getNextNodeIndex();
         if (nextIdx < path.getNodeCount()) {
            Node currentNext = path.getNode(nextIdx);
            int climbEndY = currentNext.y;
            boolean trackingColumn = false;

            for (int i = nextIdx; i < path.getNodeCount(); i++) {
               Node n = path.getNode(i);
               BlockPos nPos = new BlockPos(n.x, n.y, n.z);
               boolean isLadderNode = this.level().getBlockState(nPos).is(BlockTags.CLIMBABLE)
                  || this.level().getBlockState(nPos.below()).is(BlockTags.CLIMBABLE);
               if (i == nextIdx || trackingColumn && isLadderNode && n.x == currentNext.x && n.z == currentNext.z) {
                  trackingColumn = isLadderNode;
                  climbEndY = n.y;
               } else {
                  if (trackingColumn && Math.abs(n.x - currentNext.x) + Math.abs(n.z - currentNext.z) <= 1 && n.y == climbEndY) {
                     climbEndY = n.y;
                  }
                  break;
               }
            }

            if (Math.abs(climbEndY - this.getY()) > 0.15) {
               return (double)climbEndY;
            }

            return (double)currentNext.y;
         }

         if (path.getTarget() != null) {
            return (double)path.getTarget().getY();
         }
      }

      if (this.getMoveControl().hasWanted()) {
         return this.getMoveControl().getWantedY();
      } else {
         return this.getTarget() != null ? this.getTarget().getY() : null;
      }
   }

   public BlockPos findMorningWalkDestination() {
      if (this.assignedBedPos == null) {
         return null;
      }

      BlockPos currentPos = this.blockPosition();
      BlockPos bestPos = null;
      double bestDistToBedSqr = 0.0;
      int searchRadius = 24;
      MutableBlockPos testPos = new MutableBlockPos();

      for (int dx = -searchRadius; dx <= searchRadius; dx++) {
         for (int dz = -searchRadius; dz <= searchRadius; dz++) {
            for (int dy = -3; dy <= 3; dy++) {
               testPos.set(currentPos.getX() + dx, currentPos.getY() + dy, currentPos.getZ() + dz);
               if (isDirtPath(this.level(), testPos)) {
                  BlockPos standPos = this.level().getBlockState(testPos).is(Blocks.DIRT_PATH) ? testPos.above() : testPos.immutable();
                  if (!isNearDangerousDrop(this.level(), standPos, 2) && !isNearHazard(this.level(), standPos, 2)) {
                     double distToBedSqr = standPos.distSqr(this.assignedBedPos);
                     if (distToBedSqr >= 64.0 && distToBedSqr <= 1225.0 && distToBedSqr > bestDistToBedSqr) {
                        bestDistToBedSqr = distToBedSqr;
                        bestPos = standPos.immutable();
                     }
                  }
               }
            }
         }
      }

      return bestPos;
   }

   private void tickHunger(ServerLevel level) {
      this.hungerTickTimer++;
      this.addExhaustion(0.008F);
      if (this.getDeltaMovement().horizontalDistanceSqr() > 5.0E-4) {
         this.addExhaustion(0.015F);
      }

      if (!this.isSleeping() && !this.isDownedQueen() && this.isAlive()) {
         if (this.isEating()) {
            this.tickEating(level);
         } else {
            if (this.eatCooldown > 0) {
               this.eatCooldown--;
            }

            if (this.eatCooldown <= 0 && !this.tryEmergencyHeal() && this.needsFood()) {
               this.tryEatFromInventory();
            }
         }
      } else if (this.isEating()) {
         this.cancelEating();
      }

      if (this.getHealth() < this.getMaxHealth()) {
         if (this.getSaturationLevel() > 0.0F && this.getFoodLevel() >= 20) {
            this.healthRegenTimer++;
            if (this.healthRegenTimer >= 40) {
               this.heal(1.0F);
               this.addExhaustion(2.0F);
               this.healthRegenTimer = 0;
               level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 1, 0.2, 0.2, 0.2, 0.02);
            }
         } else if (this.getFoodLevel() >= 18) {
            this.healthRegenTimer++;
            if (this.healthRegenTimer >= 60) {
               this.heal(1.0F);
               this.addExhaustion(2.5F);
               this.healthRegenTimer = 0;
               level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 1, 0.2, 0.2, 0.2, 0.02);
            }
         } else {
            this.healthRegenTimer = 0;
         }
      } else {
         this.healthRegenTimer = 0;
      }

      if (this.getFoodLevel() <= 0) {
         this.starvationTimer++;
         if (this.starvationTimer >= 80) {
            if (this.getHealth() > 1.0F) {
               this.hurtServer(level, this.damageSources().starve(), 1.0F);
            }

            this.starvationTimer = 0;
         }
      } else {
         this.starvationTimer = 0;
      }
   }

   public void addExhaustion(float amount) {
      this.exhaustionLevel += amount;

      while (this.exhaustionLevel >= 4.0F) {
         this.exhaustionLevel -= 4.0F;
         if (this.getSaturationLevel() > 0.0F) {
            this.setSaturationLevel(Math.max(0.0F, this.getSaturationLevel() - 1.0F));
         } else if (this.getFoodLevel() > 0) {
            this.setFoodLevel(Math.max(0, this.getFoodLevel() - 1));
         }
      }
   }

   public boolean tryEatFromInventory() {
      if (!this.isSleeping() && !this.isDownedQueen() && this.isAlive() && !this.isEating() && this.eatCooldown <= 0 && this.needsFood()) {
         int i = 0;

         ItemStack stack;
         FoodProperties food;
         while (true) {
            if (i >= this.inventory.getContainerSize()) {
               return false;
            }

            stack = this.inventory.getItem(i);
            food = (FoodProperties)stack.get(DataComponents.FOOD);
            if (food != null) {
               if (!stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE) && !stack.is(Items.GOLDEN_CARROT)) {
                  break;
               }

               boolean isCritical = this.getHealth() / this.getMaxHealth() <= 0.3F;
               boolean inDuelOrWar = this.isInPlayerDuel() || this.isInQueenDuel() || this.getTarget() != null || this.isInPowerStruggle();
               if (isCritical || inDuelOrWar) {
                  break;
               }
            }

            i++;
         }

         return this.startEating(stack, food);
      } else {
         return false;
      }
   }

   public boolean tryEmergencyHeal() {
      if (!this.isSleeping() && !this.isDownedQueen() && this.isAlive() && !this.isEating() && this.eatCooldown <= 0) {
         boolean isCritical = this.getHealth() / this.getMaxHealth() <= 0.3F;
         boolean inDuelOrWar = this.isInPlayerDuel() || this.isInQueenDuel() || this.getTarget() != null || this.isInPowerStruggle();
         if (isCritical || inDuelOrWar && this.getHealth() < this.getMaxHealth()) {
            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
               ItemStack stack = this.inventory.getItem(i);
               if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT)) {
                  FoodProperties food = (FoodProperties)stack.get(DataComponents.FOOD);
                  if (food != null) {
                     return this.startEating(stack, food);
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean startEating(ItemStack stack, FoodProperties food) {
      if (this.isSleeping() || this.isDownedQueen() || !this.isAlive() || this.isEating() || this.eatCooldown > 0) {
         return false;
      } else if (!stack.isEmpty() && food != null) {
         ItemStack singleItem = stack.copyWithCount(1);
         stack.shrink(1);
         this.currentEatingItem = singleItem;
         this.currentEatingFood = food;
         this.eatAnimationTicks = 25;
         this.setIsEating(true);
         this.triggerEatAnimation();
         this.getNavigation().stop();
         return true;
      } else {
         return false;
      }
   }

   public void eat(ItemStack stack, FoodProperties food) {
      this.startEating(stack, food);
   }

   private void tickEating(ServerLevel level) {
      if (!this.isSleeping() && !this.isDownedQueen() && this.isAlive()) {
         this.getNavigation().stop();
         this.setDeltaMovement(this.getDeltaMovement().multiply(0.2, 1.0, 0.2));
         this.eatAnimationTicks--;
         if (this.eatAnimationTicks == 15 || this.eatAnimationTicks == 5) {
            this.playSound((SoundEvent)SoundEvents.GENERIC_EAT.value(), 0.7F, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.2F);
            if (!this.currentEatingItem.isEmpty()) {
               level.sendParticles(
                  new ItemParticleOption(ParticleTypes.ITEM, this.currentEatingItem.getItem()),
                  this.getX(),
                  this.getY() + 1.2,
                  this.getZ(),
                  6,
                  0.15,
                  0.15,
                  0.15,
                  0.04
               );
            }
         }

         if (this.eatAnimationTicks <= 0) {
            this.finishEating(level);
         }
      } else {
         this.cancelEating();
      }
   }

   private void finishEating(ServerLevel level) {
      if (this.currentEatingFood != null) {
         int nutrition = this.currentEatingFood.nutrition();
         float saturationModifier = this.currentEatingFood.saturation();
         float saturationAdded = nutrition * saturationModifier * 2.0F;
         int newFood = Math.min(20, this.getFoodLevel() + nutrition);
         float newSat = Math.min(newFood, this.getSaturationLevel() + saturationAdded);
         this.setFoodLevel(newFood);
         this.setSaturationLevel(newSat);
         if (this.currentEatingItem.is(Items.GOLDEN_APPLE)) {
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
         } else if (this.currentEatingItem.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 1));
            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 0));
            this.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0));
            this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 3));
         } else if (this.currentEatingItem.is(Items.GOLDEN_CARROT)) {
            this.heal(6.0F);
         }
      }

      this.playSound(SoundEvents.PLAYER_BURP, 0.45F, 1.2F + (this.random.nextFloat() - this.random.nextFloat()) * 0.15F);
      if (!this.currentEatingItem.isEmpty()) {
         level.sendParticles(
            new ItemParticleOption(ParticleTypes.ITEM, this.currentEatingItem.getItem()), this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.2, 0.2, 0.2, 0.05
         );
      }

      this.currentEatingItem = ItemStack.EMPTY;
      this.currentEatingFood = null;
      this.setIsEating(false);
      this.eatCooldown = 8;
   }

   public void cancelEating() {
      this.setIsEating(false);
      this.eatAnimationTicks = 0;
      this.eatCooldown = 0;
      this.currentEatingItem = ItemStack.EMPTY;
      this.currentEatingFood = null;
   }

   public void tryCraftBread() {
      if (!this.isSleeping() && (!this.isSubdita() || this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER)) {
         boolean isFarmer = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
         if (isFarmer || this.isCookingAndCraftingTime() || !this.hasFreeInventorySlot()) {
            int totalWheat = 0;

            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
               ItemStack stack = this.inventory.getItem(i);
               if (stack.is(Items.WHEAT)) {
                  totalWheat += stack.getCount();
               }
            }

            int availableWheat = isFarmer ? Math.max(0, totalWheat - FARMER_TARGET_STACK_SIZE) : totalWheat;
            if (availableWheat >= 3) {
               int breadToCraft = availableWheat / 3;
               int wheatToRemove = breadToCraft * 3;
               int removed = 0;

               for (int i = 0; i < this.inventory.getContainerSize() && removed < wheatToRemove; i++) {
                  ItemStack stack = this.inventory.getItem(i);
                  if (stack.is(Items.WHEAT)) {
                     int canRemove = Math.min(stack.getCount(), wheatToRemove - removed);
                     stack.shrink(canRemove);
                     removed += canRemove;
                  }
               }

               int outputBread = this.getProfessionTier() >= 2 ? breadToCraft * 2 : breadToCraft;
               ItemStack breadStack = new ItemStack(Items.BREAD, outputBread);
               ItemStack leftover = this.inventory.addItem(breadStack);
               Level var10;
               if (!leftover.isEmpty() && (var10 = this.level()) instanceof ServerLevel) {
                  ServerLevel serverLevel = (ServerLevel)var10;
                  this.spawnAtLocation(serverLevel, leftover);
               }

               this.playSound(SoundEvents.VILLAGER_WORK_FARMER, 0.8F, 1.0F);
               this.playSound(SoundEvents.ITEM_PICKUP, 0.4F, 1.2F);
               Level var12;
               if ((var12 = this.level()) instanceof ServerLevel) {
                  ServerLevel serverLevel = (ServerLevel)var12;
                  serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
               }

               if (this.needsFood()) {
                  this.tryEatFromInventory();
               }
            }
         }
      }
   }

   public void tryCraftAlchemySupplies() {
      if (!this.isSleeping() && (!this.isSubdita() || this.getProfession() == AbstractTribalEntity.KoboldProfession.ALCHEMIST)) {
         int totalGoldIngots = 0;
         int totalGoldNuggets = 0;
         int totalApples = 0;
         int totalCarrots = 0;

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (stack.is(Items.GOLD_INGOT)) {
               totalGoldIngots += stack.getCount();
            } else if (stack.is(Items.GOLD_NUGGET)) {
               totalGoldNuggets += stack.getCount();
            } else if (stack.is(Items.APPLE)) {
               totalApples += stack.getCount();
            } else if (stack.is(Items.CARROT)) {
               totalCarrots += stack.getCount();
            }
         }

         int tier = this.getProfessionTier();
         if (totalGoldIngots > 0 && totalGoldNuggets < 8 && totalCarrots > 0) {
            this.shrinkItemInInventory(Items.GOLD_INGOT, 1);
            totalGoldIngots--;
            ItemStack nuggets = new ItemStack(Items.GOLD_NUGGET, 9);
            ItemStack leftover = this.inventory.addItem(nuggets);
            Level var8;
            if (!leftover.isEmpty() && (var8 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var8;
               this.spawnAtLocation(sl, leftover);
            }

            totalGoldNuggets += 9;
         }

         int ingotCost = tier >= 3 && this.random.nextFloat() < 0.15F ? 6 : 8;
         if (totalGoldIngots >= ingotCost && totalApples >= 1) {
            this.shrinkItemInInventory(Items.GOLD_INGOT, ingotCost);
            this.shrinkItemInInventory(Items.APPLE, 1);
            ItemStack goldenApple = new ItemStack(Items.GOLDEN_APPLE, 1);
            ItemStack leftover = this.inventory.addItem(goldenApple);
            Level var19;
            if (!leftover.isEmpty() && (var19 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var19;
               this.spawnAtLocation(sl, leftover);
            }

            this.playSound(SoundEvents.BREWING_STAND_BREW, 0.9F, 1.2F);
            Level var10;
            if ((var10 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var10;
               sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            }

            this.addProfessionXP(tier >= 3 ? 15 : 8);
         }

         if (totalGoldNuggets >= 8 && totalCarrots >= 1) {
            this.shrinkItemInInventory(Items.GOLD_NUGGET, 8);
            this.shrinkItemInInventory(Items.CARROT, 1);
            int carrotYield = tier >= 2 ? 2 : 1;
            ItemStack goldenCarrot = new ItemStack(Items.GOLDEN_CARROT, carrotYield);
            ItemStack leftover = this.inventory.addItem(goldenCarrot);
            Level var20;
            if (!leftover.isEmpty() && (var20 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var20;
               this.spawnAtLocation(sl, leftover);
            }

            this.playSound(SoundEvents.BREWING_STAND_BREW, 0.9F, 1.2F);
            Level var22;
            if ((var22 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var22;
               sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            }

            this.addProfessionXP(tier >= 2 ? 6 : 3);
         }
      }
   }

   public void shrinkItemInInventory(Item item, int count) {
      int remaining = count;

      for (int i = 0; i < this.inventory.getContainerSize() && remaining > 0; i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(item)) {
            int toShrink = Math.min(stack.getCount(), remaining);
            stack.shrink(toShrink);
            remaining -= toShrink;
         }
      }
   }

   public boolean hasPlantableSeeds() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isPlantableSeed(stack)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isPlantableSeed(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(Items.WHEAT_SEEDS) || stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT_SEEDS);
   }

   public BlockState getCropForSeed(ItemStack stack) {
      if (stack.is(Items.WHEAT_SEEDS)) {
         return Blocks.WHEAT.defaultBlockState();
      } else if (stack.is(Items.CARROT)) {
         return Blocks.CARROTS.defaultBlockState();
      } else if (stack.is(Items.POTATO)) {
         return Blocks.POTATOES.defaultBlockState();
      } else {
         return stack.is(Items.BEETROOT_SEEDS) ? Blocks.BEETROOTS.defaultBlockState() : null;
      }
   }

   public ItemStack takeOneSeed() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isPlantableSeed(stack)) {
            return this.inventory.removeItem(i, 1);
         }
      }

      return ItemStack.EMPTY;
   }

   public static Container getChestContainer(Level level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      Block var4;
      if ((var4 = state.getBlock()) instanceof ChestBlock) {
         ChestBlock chestBlock = (ChestBlock)var4;
         Container c = ChestBlock.getContainer(chestBlock, state, level, pos, true);
         if (c != null) {
            return c;
         }
      }

      return level.getBlockEntity(pos) instanceof Container container ? container : null;
   }

   public static BlockPos getCanonicalChestPos(Level level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)) {
         ChestType type = (ChestType)state.getValue(ChestBlock.TYPE);
         if (type != ChestType.SINGLE) {
            Direction connectedDir = ChestBlock.getConnectedDirection(state);
            BlockPos other = pos.relative(connectedDir);
            if (pos.compareTo(other) < 0) {
               return pos.immutable();
            }

            return other.immutable();
         }
      }

      return pos.immutable();
   }

   public static ItemStack getFramedItemStack(Level level, BlockPos pos) {
      AABB box = new AABB(pos).inflate(1.75, 2.5, 1.75);
      List<ItemFrame> frames = level.getEntitiesOfClass(ItemFrame.class, box, f -> !f.getItem().isEmpty() && f.isAlive());
      if (!frames.isEmpty()) {
         frames.sort(Comparator.comparingDouble(f -> f.distanceToSqr(Vec3.atCenterOf(pos))));
         return frames.get(0).getItem();
      } else {
         return ItemStack.EMPTY;
      }
   }

   public static AbstractTribalEntity.ChestCategory getCategoryFromItemFrame(Level level, BlockPos pos) {
      ItemStack framed = getFramedItemStack(level, pos);
      return !framed.isEmpty() ? getCategoryForItem(framed) : null;
   }

   public static AbstractTribalEntity.ChestCategory getChestPurpose(Level level, BlockPos pos) {
      BlockPos canonical = getCanonicalChestPos(level, pos);
      AbstractTribalEntity.ChestCategory fromFrame = getCategoryFromItemFrame(level, pos);
      if (fromFrame == null && !canonical.equals(pos)) {
         fromFrame = getCategoryFromItemFrame(level, canonical);
      }

      if (fromFrame == null) {
         BlockState state = level.getBlockState(canonical);
         if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)) {
            ChestType type = (ChestType)state.getValue(ChestBlock.TYPE);
            if (type != ChestType.SINGLE) {
               Direction dir = ChestBlock.getConnectedDirection(state);
               BlockPos other = canonical.relative(dir);
               fromFrame = getCategoryFromItemFrame(level, other);
            }
         }
      }

      if (fromFrame != null) {
         CLAIMED_CHEST_PURPOSES.put(canonical, fromFrame);
         return fromFrame;
      } else {
         return CLAIMED_CHEST_PURPOSES.containsKey(canonical) ? CLAIMED_CHEST_PURPOSES.get(canonical) : null;
      }
   }

   public static void setChestPurpose(Level level, BlockPos pos, AbstractTribalEntity.ChestCategory category) {
      BlockPos canonical = getCanonicalChestPos(level, pos);
      if (category != null) {
         CLAIMED_CHEST_PURPOSES.put(canonical, category);
      }
   }

   public static boolean isMisplacedItemForCategory(ItemStack stack, AbstractTribalEntity.ChestCategory chestCat) {
      if (!stack.isEmpty() && chestCat != null && chestCat != AbstractTribalEntity.ChestCategory.MISC) {
         switch (chestCat) {
            case FOOD:
               if (!stack.has(DataComponents.FOOD) && !stack.is(Items.WHEAT)) {
                  return true;
               }

               return false;
            case SEEDS:
               if (isPureSeed(stack)) {
                  return false;
               } else {
                  if (!stack.is(Items.CARROT) && !stack.is(Items.POTATO)) {
                     return true;
                  }

                  return false;
               }
            case TERRAIN:
               Item var3;
               if ((var3 = stack.getItem()) instanceof BlockItem) {
                  BlockItem bi = (BlockItem)var3;
                  return !isTerrainBlock(bi.getBlock());
               }

               return true;
            case BUILDING:
               if (getCategoryForItem(stack) != AbstractTribalEntity.ChestCategory.BUILDING) {
                  return true;
               }

               return false;
            case MINERALS:
               return !isMineralOrResource(stack);
            case MEDICAL:
               if (getCategoryForItem(stack) != AbstractTribalEntity.ChestCategory.MEDICAL) {
                  return true;
               }

               return false;
            default:
               return false;
         }
      } else {
         return false;
      }
   }

   public static boolean isPureSeed(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.is(Items.WHEAT_SEEDS)
            || stack.is(Items.BEETROOT_SEEDS)
            || stack.is(Items.MELON_SEEDS)
            || stack.is(Items.PUMPKIN_SEEDS)
            || stack.is(Items.TORCHFLOWER_SEEDS)
            || stack.is(Items.PITCHER_POD);
   }

   public boolean hasPureSeedsInInventory() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isPureSeed(stack)) {
            return true;
         }
      }

      return false;
   }

   public boolean hasEmptyFarmlandNearby(int range) {
      BlockPos current = this.blockPosition();
      MutableBlockPos pos = new MutableBlockPos();
      Level level = this.level();

      for (int dx = -range; dx <= range; dx++) {
         for (int dy = -3; dy <= 3; dy++) {
            for (int dz = -range; dz <= range; dz++) {
               pos.set(current.getX() + dx, current.getY() + dy, current.getZ() + dz);
               if (level.getBlockState(pos).is(Blocks.FARMLAND) && level.getBlockState(pos.above()).isAir()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean isMineralOrResource(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.COAL_BLOCK)) {
         return true;
      }

      if (stack.is(Items.RAW_IRON) || stack.is(Items.IRON_INGOT) || stack.is(Items.IRON_NUGGET) || stack.is(Items.RAW_IRON_BLOCK) || stack.is(Items.IRON_BLOCK)
         )
       {
         return true;
      }

      if (stack.is(Items.RAW_GOLD) || stack.is(Items.GOLD_INGOT) || stack.is(Items.GOLD_NUGGET) || stack.is(Items.RAW_GOLD_BLOCK) || stack.is(Items.GOLD_BLOCK)
         )
       {
         return true;
      }

      if (stack.is(Items.RAW_COPPER) || stack.is(Items.COPPER_INGOT) || stack.is(Items.RAW_COPPER_BLOCK)) {
         return true;
      }

      if (stack.is(Items.DIAMOND) || stack.is(Items.DIAMOND_BLOCK)) {
         return true;
      }

      if (stack.is(Items.EMERALD) || stack.is(Items.EMERALD_BLOCK)) {
         return true;
      }

      if (stack.is(Items.LAPIS_LAZULI) || stack.is(Items.LAPIS_BLOCK)) {
         return true;
      }

      if (stack.is(Items.REDSTONE) || stack.is(Items.REDSTONE_BLOCK)) {
         return true;
      }

      if (stack.is(Items.NETHERITE_INGOT) || stack.is(Items.NETHERITE_SCRAP) || stack.is(Items.NETHERITE_BLOCK) || stack.is(Items.ANCIENT_DEBRIS)) {
         return true;
      }

      if (stack.is(Items.QUARTZ) || stack.is(Items.QUARTZ_BLOCK)) {
         return true;
      }

      if (stack.is(Items.AMETHYST_SHARD) || stack.is(Items.AMETHYST_BLOCK)) {
         return true;
      }

      if (stack.is(ItemTags.COALS)) {
         return true;
      }

      Item var2;
      if ((var2 = stack.getItem()) instanceof BlockItem) {
         BlockItem blockItem = (BlockItem)var2;
         Block b = blockItem.getBlock();
         if (b == Blocks.COAL_ORE
            || b == Blocks.DEEPSLATE_COAL_ORE
            || b == Blocks.IRON_ORE
            || b == Blocks.DEEPSLATE_IRON_ORE
            || b == Blocks.COPPER_ORE
            || b == Blocks.DEEPSLATE_COPPER_ORE
            || b == Blocks.GOLD_ORE
            || b == Blocks.DEEPSLATE_GOLD_ORE
            || b == Blocks.REDSTONE_ORE
            || b == Blocks.DEEPSLATE_REDSTONE_ORE
            || b == Blocks.EMERALD_ORE
            || b == Blocks.DEEPSLATE_EMERALD_ORE
            || b == Blocks.LAPIS_ORE
            || b == Blocks.DEEPSLATE_LAPIS_ORE
            || b == Blocks.DIAMOND_ORE
            || b == Blocks.DEEPSLATE_DIAMOND_ORE
            || b == Blocks.NETHER_GOLD_ORE
            || b == Blocks.NETHER_QUARTZ_ORE
            || b == Blocks.ANCIENT_DEBRIS) {
            return true;
         }
      }

      return false;
   }

   public static boolean isTerrainBlock(Block block) {
      if (block == Blocks.DIRT
         || block == Blocks.GRASS_BLOCK
         || block == Blocks.COARSE_DIRT
         || block == Blocks.ROOTED_DIRT
         || block == Blocks.MUD
         || block == Blocks.CLAY
         || block == Blocks.PODZOL
         || block == Blocks.MYCELIUM
         || block == Blocks.FARMLAND
         || block == Blocks.DIRT_PATH
         || block == Blocks.MUDDY_MANGROVE_ROOTS) {
         return true;
      } else if (block == Blocks.SAND
         || block == Blocks.RED_SAND
         || block == Blocks.GRAVEL
         || block == Blocks.SUSPICIOUS_SAND
         || block == Blocks.SUSPICIOUS_GRAVEL) {
         return true;
      } else if (block == Blocks.STONE
         || block == Blocks.DEEPSLATE
         || block == Blocks.ANDESITE
         || block == Blocks.DIORITE
         || block == Blocks.GRANITE
         || block == Blocks.TUFF
         || block == Blocks.CALCITE
         || block == Blocks.DRIPSTONE_BLOCK) {
         return true;
      } else if (block != Blocks.NETHERRACK
         && block != Blocks.SOUL_SAND
         && block != Blocks.SOUL_SOIL
         && block != Blocks.BASALT
         && block != Blocks.SMOOTH_BASALT
         && block != Blocks.BLACKSTONE
         && block != Blocks.END_STONE) {
         return block != Blocks.SNOW_BLOCK && block != Blocks.SNOW && block != Blocks.ICE && block != Blocks.PACKED_ICE && block != Blocks.BLUE_ICE
            ? block == Blocks.SANDSTONE || block == Blocks.RED_SANDSTONE
            : true;
      } else {
         return true;
      }
   }

   public static AbstractTribalEntity.ChestCategory getCategoryForItem(ItemStack stack) {
      if (stack.isEmpty()) {
         return AbstractTribalEntity.ChestCategory.MISC;
      } else if (stack.is(Items.GOLDEN_APPLE)
         || stack.is(Items.ENCHANTED_GOLDEN_APPLE)
         || stack.is(Items.GOLDEN_CARROT)
         || stack.is(Items.POTION)
         || stack.is(Items.SPLASH_POTION)
         || stack.is(Items.LINGERING_POTION)) {
         return AbstractTribalEntity.ChestCategory.MEDICAL;
      } else if (stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)) {
         return AbstractTribalEntity.ChestCategory.FOOD;
      } else if (isPureSeed(stack)) {
         return AbstractTribalEntity.ChestCategory.SEEDS;
      } else if (isMineralOrResource(stack)) {
         return AbstractTribalEntity.ChestCategory.MINERALS;
      } else {
         Item var2;
         if ((var2 = stack.getItem()) instanceof BlockItem) {
            BlockItem blockItem = (BlockItem)var2;
            Block block = blockItem.getBlock();
            return isTerrainBlock(block) ? AbstractTribalEntity.ChestCategory.TERRAIN : AbstractTribalEntity.ChestCategory.BUILDING;
         } else {
            return AbstractTribalEntity.ChestCategory.MISC;
         }
      }
   }

   public boolean hasTerrainBlocksToStore() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.TERRAIN) {
            return true;
         }
      }

      return false;
   }

   public boolean hasBuildingBlocksToStore() {
      boolean isFarmer = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isFarmer && isHarvestCropItem(stack)) {
            continue;
         }
         if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.BUILDING) {
            return true;
         }
      }

      return false;
   }

   public boolean hasMineralsToStore() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.MINERALS) {
            return true;
         }
      }

      return false;
   }

   public boolean hasMedicalItemsToStore() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.MEDICAL) {
            int toKeep = !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE) ? 2 : 1;
            if (stack.getCount() > toKeep) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean hasBlocksToStore() {
      return this.hasTerrainBlocksToStore() || this.hasBuildingBlocksToStore();
   }

   public static float getFoodSaturationScore(ItemStack stack) {
      FoodProperties food = (FoodProperties)stack.get(DataComponents.FOOD);
      return food == null ? 0.0F : food.nutrition() * food.saturation() * 2.0F;
   }

   public int getTotalFoodCount() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if ((stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)) && !isRawMeat(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public int getWheatCount() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(Items.WHEAT)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public List<AbstractTribalEntity.FoodTypeEntry> getFoodTypesInInventory() {
      Map<Item, AbstractTribalEntity.FoodTypeEntry> map = new LinkedHashMap<>();

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.has(DataComponents.FOOD) && !isRawMeat(stack)) {
            Item item = stack.getItem();
            AbstractTribalEntity.FoodTypeEntry entry = map.get(item);
            if (entry == null) {
               entry = new AbstractTribalEntity.FoodTypeEntry(item, stack.getCount(), getFoodSaturationScore(stack));
               map.put(item, entry);
            } else {
               entry.count = entry.count + stack.getCount();
            }
         }
      }

      List<AbstractTribalEntity.FoodTypeEntry> list = new ArrayList<>(map.values());
      list.sort((a, b) -> Float.compare(b.saturationScore, a.saturationScore));
      return list;
   }

   public int getSeedCount() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isPureSeed(stack) || isPlantableSeed(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public int getInventoryArrowCount() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.ARROWS)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public static boolean isFarmerHarvestedProductOrSeed(ItemStack stack) {
      if (stack.isEmpty()) return false;
      return isFarmerHarvestedProductOrSeed(stack.getItem());
   }

   public static boolean isFarmerHarvestedProductOrSeed(Item item) {
      return item == Items.WHEAT
            || item == Items.CARROT
            || item == Items.POTATO
            || item == Items.BEETROOT
            || item == Items.SWEET_BERRIES
            || item == Items.MELON_SLICE
            || item == Items.MELON
            || item == Items.PUMPKIN
            || item == Items.WHEAT_SEEDS
            || item == Items.BEETROOT_SEEDS
            || item == Items.MELON_SEEDS
            || item == Items.PUMPKIN_SEEDS
            || item == Items.TORCHFLOWER_SEEDS
            || item == Items.PITCHER_POD;
   }

   public static boolean isFarmerAnimalFeed(Item item) {
      return item == Items.WHEAT
            || item == Items.CARROT
            || item == Items.POTATO
            || item == Items.BEETROOT
            || item == Items.SWEET_BERRIES
            || item == Items.WHEAT_SEEDS
            || item == Items.BEETROOT_SEEDS
            || item == Items.MELON_SEEDS
            || item == Items.PUMPKIN_SEEDS;
   }

   public int getFarmerSurplusForCompost(Item item) {
      if (this.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER) {
         return Integer.MAX_VALUE;
      }
      if (item == Items.POISONOUS_POTATO) {
         return this.countItemInInventory(item);
      }
      if (!isFarmerHarvestedProductOrSeed(item)) {
         return 0;
      }
      int count = this.countItemInInventory(item);
      if (count <= FARMER_TARGET_STACK_SIZE) {
         FarmerSurplusRecord rec = this.farmerSurplusTracker.get(item);
         if (rec != null) rec.reset();
         return 0;
      }

      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      int currentInvSurplus = count - FARMER_TARGET_STACK_SIZE;
      int totalSurplus = currentInvSurplus + rec.compostUsed + rec.feedUsed + rec.storeUsed;
      int compostShare = isFarmerAnimalFeed(item) ? (totalSurplus / 3) : (totalSurplus / 2);
      int avail = Math.max(0, compostShare - rec.compostUsed);
      return Math.min(avail, currentInvSurplus);
   }

   public int getFarmerSurplusForFeeding(Item item) {
      if (this.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER) {
         return this.countItemInInventory(item);
      }
      if (!isFarmerHarvestedProductOrSeed(item) || !isFarmerAnimalFeed(item)) {
         return 0;
      }
      int count = this.countItemInInventory(item);
      if (count <= FARMER_TARGET_STACK_SIZE) {
         FarmerSurplusRecord rec = this.farmerSurplusTracker.get(item);
         if (rec != null) rec.reset();
         return 0;
      }

      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      int currentInvSurplus = count - FARMER_TARGET_STACK_SIZE;
      int totalSurplus = currentInvSurplus + rec.compostUsed + rec.feedUsed + rec.storeUsed;
      int feedShare = totalSurplus / 3;
      int avail = Math.max(0, feedShare - rec.feedUsed);
      return Math.min(avail, currentInvSurplus);
   }

   public int getFarmerSurplusForStorage(Item item) {
      if (this.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER) {
         return Integer.MAX_VALUE;
      }
      if (!isFarmerHarvestedProductOrSeed(item)) {
         return Integer.MAX_VALUE;
      }
      int count = this.countItemInInventory(item);
      if (count <= FARMER_TARGET_STACK_SIZE) {
         FarmerSurplusRecord rec = this.farmerSurplusTracker.get(item);
         if (rec != null) rec.reset();
         return 0;
      }

      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      int currentInvSurplus = count - FARMER_TARGET_STACK_SIZE;
      int totalSurplus = currentInvSurplus + rec.compostUsed + rec.feedUsed + rec.storeUsed;
      int compostShare = isFarmerAnimalFeed(item) ? (totalSurplus / 3) : (totalSurplus / 2);
      int feedShare = isFarmerAnimalFeed(item) ? (totalSurplus / 3) : 0;
      int storeShare = totalSurplus - compostShare - feedShare;
      int avail = Math.max(0, storeShare - rec.storeUsed);
      return Math.min(avail, currentInvSurplus);
   }

   public void recordFarmerCompostUsed(Item item, int amount) {
      if (amount <= 0 || item == Items.POISONOUS_POTATO) return;
      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      rec.compostUsed += amount;
      if (this.countItemInInventory(item) <= FARMER_TARGET_STACK_SIZE) {
         rec.reset();
      }
   }

   public void recordFarmerFeedUsed(Item item, int amount) {
      if (amount <= 0) return;
      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      rec.feedUsed += amount;
      if (this.countItemInInventory(item) <= FARMER_TARGET_STACK_SIZE) {
         rec.reset();
      }
   }

   public void recordFarmerStoreUsed(Item item, int amount) {
      if (amount <= 0) return;
      FarmerSurplusRecord rec = this.farmerSurplusTracker.computeIfAbsent(item, k -> new FarmerSurplusRecord());
      rec.storeUsed += amount;
      if (this.countItemInInventory(item) <= FARMER_TARGET_STACK_SIZE) {
         rec.reset();
      }
   }

   public boolean hasExcessFoodToStore() {
      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (!stack.isEmpty() && isHarvestCropItem(stack)) {
               if (this.getFarmerSurplusForStorage(stack.getItem()) > 0) {
                  return true;
               }
            }
         }
         return false;
      }
      if (!this.isStorageAndOrganizationTime()) {
         return this.getTotalFoodCount() > 8;
      } else {
         return this.getTotalFoodCount() > 2
            || this.getWheatCount() > 0
            || this.hasRawMeatInInventory() && this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER;
      }
   }

   public boolean hasSurplusSeeds() {
      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (!stack.isEmpty() && isSeedItem(stack)) {
               if (this.getFarmerSurplusForStorage(stack.getItem()) > 0) {
                  return true;
               }
            }
         }
         return false;
      } else {
         return this.getSeedCount() > 0;
      }
   }

   public boolean needsSeedsRestock() {
      return this.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER ? false : !this.hasPlantableSeeds() && this.hasEmptyFarmlandNearby(16);
   }

   public boolean needsEquipmentUpgrade() {
      if (this.isMagicUser()) {
         return false;
      }

      EquipmentSlot[] var4 = ARMOR_SLOTS;
      int var3 = ARMOR_SLOTS.length;

      for (int var2 = 0; var2 < var3; var2++) {
         EquipmentSlot slot = var4[var2];
         if (this.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }

      if (this.isDefender()) {
         int currentTier = getItemEquipmentTier(this.getMainHandItem());
         if (currentTier < this.getVillageTier().getLevel()) {
            return true;
         }
      }

      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.MINER
         || this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER
         || this.getProfession() == AbstractTribalEntity.KoboldProfession.CARPENTER
         || this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER
         || this.getProfession() == AbstractTribalEntity.KoboldProfession.BUILDER) {
         int currentTier = getItemEquipmentTier(this.getMainHandItem());
         if (currentTier < this.getVillageTier().getLevel()) {
            return true;
         }
      }

      return false;
   }

   public boolean hasEquipmentUpgradeInContainer(Container container) {
      if (this.isMagicUser()) {
         return false;
      }

      EquipmentSlot[] cand = ARMOR_SLOTS;
      int candx = ARMOR_SLOTS.length;

      for (int i = 0; i < candx; i++) {
         EquipmentSlot slot = cand[i];
         ItemStack current = this.getItemBySlot(slot);
         double currentRating = this.getArmorRating(current, slot);

         for (int ix = 0; ix < container.getContainerSize(); ix++) {
            ItemStack candxx = container.getItem(ix);
            if (!candxx.isEmpty()
               && this.isEquipmentAllowedByTribeTier(candxx)
               && this.fitsArmorSlot(candxx, slot)
               && this.getArmorRating(candxx, slot) > currentRating) {
               return true;
            }
         }
      }

      if (this.isDefender()) {
         double currentRating = isWeapon(this.getMainHandItem()) ? this.evaluateWeaponRating(this.getMainHandItem()) : -1.0;

         for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack candxx = container.getItem(i);
            if (!candxx.isEmpty() && this.isEquipmentAllowedByTribeTier(candxx) && isWeapon(candxx) && this.evaluateWeaponRating(candxx) > currentRating) {
               return true;
            }
         }
      }

      if (!this.isDefender()) {
         int currentTier = getItemEquipmentTier(this.getMainHandItem());

         for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack candxx = container.getItem(i);
            if (!candxx.isEmpty()
               && this.isEquipmentAllowedByTribeTier(candxx)
               && this.isAppropriateToolForProfession(candxx)
               && getItemEquipmentTier(candxx) > currentTier) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean isEssentialPersonalItem(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else if (stack.is((Item)ModItems.BACULO.get())) {
         return true;
      } else if (stack.has(DataComponents.EQUIPPABLE)
         || stack.is(ItemTags.HEAD_ARMOR)
         || stack.is(ItemTags.CHEST_ARMOR)
         || stack.is(ItemTags.LEG_ARMOR)
         || stack.is(ItemTags.FOOT_ARMOR)) {
         return true;
      } else if (isWeapon(stack) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
         return true;
      } else if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER && isFarmerHarvestedProductOrSeed(stack)) {
         return true;
      } else if (!stack.has(DataComponents.FOOD) && !stack.is(Items.WHEAT)) {
         return !isPureSeed(stack) && !isPlantableSeed(stack) ? stack.is(ItemTags.ARROWS) : true;
      } else {
         return true;
      }
   }

   public boolean hasMiscItemsToStore() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (!stack.isEmpty() && !this.isEssentialPersonalItem(stack)) {
            AbstractTribalEntity.ChestCategory cat = getCategoryForItem(stack);
            if (cat == AbstractTribalEntity.ChestCategory.MISC) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean hasFreeInventorySlot() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (this.inventory.getItem(i).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public static List<BlockPos> findNearbyUniqueChests(Level level, BlockPos center, int radius, int yRadius) {
      Set<BlockPos> unique = new LinkedHashSet<>();
      MutableBlockPos pos = new MutableBlockPos();
      int cx = center.getX();
      int cy = center.getY();
      int cz = center.getZ();

      for (int dy = -yRadius; dy <= yRadius; dy++) {
         for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
               pos.set(cx + dx, cy + dy, cz + dz);
               BlockState state = level.getBlockState(pos);
               if (state.getBlock() instanceof ChestBlock || state.is(Blocks.BARREL)) {
                  BlockPos canonical = getCanonicalChestPos(level, pos);
                  Container c = getChestContainer(level, canonical);
                  if (c != null) {
                     unique.add(canonical.immutable());
                  }
               }
            }
         }
      }

      List<BlockPos> list = new ArrayList<>(unique);
      list.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
      return list;
   }

   public @Nullable BlockPos findBestChestForSeeds(List<BlockPos> chests) {
      BlockPos fallbackChest = null;
      boolean isFarmer = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;

      for (int pass = 0; pass < (isFarmer ? 2 : 1); pass++) {
         boolean requireBarrel = isFarmer && pass == 0;
         for (BlockPos pos : chests) {
            if (requireBarrel && !this.level().getBlockState(pos).is(Blocks.BARREL)) {
               continue;
            }

            Container c = getChestContainer(this.level(), pos);
            if (c != null && !c.isEmpty()) {
               boolean hasSeeds = false;

               for (int i = 0; i < c.getContainerSize(); i++) {
                  ItemStack stack = c.getItem(i);
                  if (isPlantableSeed(stack) || (isFarmer && isSeedItem(stack))) {
                     hasSeeds = true;
                     break;
                  }
               }

               if (hasSeeds) {
                  AbstractTribalEntity.ChestCategory purpose = getChestPurpose(this.level(), pos);
                  if (purpose == AbstractTribalEntity.ChestCategory.SEEDS || purpose == null) {
                     return pos;
                  }

                  if (fallbackChest == null) {
                     fallbackChest = pos;
                  }
               }
            }
         }
         if (fallbackChest != null) {
            return fallbackChest;
         }
      }

      return fallbackChest;
   }

   public AbstractTribalEntity.@Nullable ChestTask findBestChestTask() {
      if (!this.isSleeping() && !this.isThreatened() && !this.isHunting()) {
         boolean isOwnedMob = this.isOwned();
         boolean isStorageTime = this.isStorageAndOrganizationTime();
         boolean isCriticalFood = this.needsFoodRestock();
         boolean isInventoryFull = !this.hasFreeInventorySlot();
         boolean isFarmer = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
         boolean isFarmerSurplus = isFarmer && (this.hasExcessFoodToStore() || this.hasSurplusSeeds());
         boolean isEquipmentNeeded = this.needsEquipmentUpgrade();
         if (!isStorageTime && !isCriticalFood && !isInventoryFull && !isFarmerSurplus && !isEquipmentNeeded) {
            return null;
         }

         int searchRadius = isFarmer ? 24 : 16;
         List<BlockPos> chests = findNearbyUniqueChests(this.level(), this.blockPosition(), searchRadius, 6);
         if (chests.isEmpty()) {
            return null;
         }

         if (!isOwnedMob) {
            chests.removeIf(p -> getCategoryFromItemFrame(this.level(), p) == null && !this.isPosInsideAnyOccupiedPlot(p.getX(), p.getZ()));
            if (chests.isEmpty()) {
               return null;
            }
         }

         AbstractTribalEntity queen = this.isRebel() ? this.getTribeQueen() : null;
         Vec3 queenPos = queen != null && queen.isAlive() ? queen.position() : null;
         if (queenPos != null) {
            chests.removeIf(p -> Vec3.atCenterOf(p).distanceTo(queenPos) > 14.0);
            if (chests.isEmpty()) {
               return null;
            }
         }

         if (this.needsFoodRestock()) {
            for (BlockPos pos : chests) {
               boolean isBarrel = this.level().getBlockState(pos).is(Blocks.BARREL);
               AbstractTribalEntity.ChestCategory purpose = getChestPurpose(this.level(), pos);
               if (purpose == AbstractTribalEntity.ChestCategory.FOOD || (isFarmer && isBarrel && (purpose == null || purpose == AbstractTribalEntity.ChestCategory.SEEDS))) {
                  Container c = getChestContainer(this.level(), pos);
                  if (c != null && !c.isEmpty()) {
                     for (int i = 0; i < c.getContainerSize(); i++) {
                        ItemStack stack = c.getItem(i);
                        if (isFarmer && !isBarrel && isHarvestCropItem(stack)) {
                           continue; // La Granjera extrae cosechas únicamente de barriles
                        }
                        if (stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)) {
                           return new AbstractTribalEntity.ChestTask(
                              pos, AbstractTribalEntity.ChestCategory.FOOD, AbstractTribalEntity.ChestAction.RESTOCK_FOOD
                           );
                        }
                     }
                  }
               }
            }
         }

         if (!isStorageTime && !isInventoryFull && !isFarmerSurplus && !isEquipmentNeeded) {
            return null;
         }

         if (this.needsSeedsRestock()) {
            BlockPos seedChest = this.findBestChestForSeeds(chests);
            if (seedChest != null) {
               return new AbstractTribalEntity.ChestTask(seedChest, AbstractTribalEntity.ChestCategory.SEEDS, AbstractTribalEntity.ChestAction.RESTOCK_SEEDS);
            }
         }

         if (this.hasRangedWeapon() && this.getInventoryArrowCount() < 8) {
            for (BlockPos pos : chests) {
               Container c = getChestContainer(this.level(), pos);
               if (c != null && !c.isEmpty()) {
                  for (int i = 0; i < c.getContainerSize(); i++) {
                     ItemStack stack = c.getItem(i);
                     if (stack.is(ItemTags.ARROWS)) {
                        return new AbstractTribalEntity.ChestTask(pos, AbstractTribalEntity.ChestCategory.MISC, AbstractTribalEntity.ChestAction.RESTOCK_ARROWS);
                     }
                  }
               }
            }
         }

         if (this.needsEquipmentUpgrade()) {
            for (BlockPos pos : chests) {
               Container c = getChestContainer(this.level(), pos);
               if (c != null && !c.isEmpty() && this.hasEquipmentUpgradeInContainer(c)) {
                  return new AbstractTribalEntity.ChestTask(pos, AbstractTribalEntity.ChestCategory.MISC, AbstractTribalEntity.ChestAction.RESTOCK_EQUIPMENT);
               }
            }
         }

         AbstractTribalEntity.ChestCategory storeCategory = null;
         BlockPos targetChest = null;
         if (this.hasMedicalItemsToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.MEDICAL);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.MEDICAL;
         }
         if (targetChest == null && this.hasExcessFoodToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.FOOD);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.FOOD;
         }
         if (targetChest == null && this.hasSurplusSeeds()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.SEEDS);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.SEEDS;
         }
         if (targetChest == null && this.hasMineralsToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.MINERALS);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.MINERALS;
         }
         if (targetChest == null && this.hasBuildingBlocksToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.BUILDING);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.BUILDING;
         }
         if (targetChest == null && this.hasTerrainBlocksToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.TERRAIN);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.TERRAIN;
         }
         if (targetChest == null && this.hasMiscItemsToStore()) {
            targetChest = this.findBestChestForCategory(chests, AbstractTribalEntity.ChestCategory.MISC);
            if (targetChest != null) storeCategory = AbstractTribalEntity.ChestCategory.MISC;
         }

         if (storeCategory != null && targetChest != null) {
            return new AbstractTribalEntity.ChestTask(targetChest, storeCategory, AbstractTribalEntity.ChestAction.STORE);
         }

         if (isStorageTime && this.hasFreeInventorySlot()) {
            for (BlockPos pos : chests) {
               AbstractTribalEntity.ChestCategory framedCat = getCategoryFromItemFrame(this.level(), pos);
               if (framedCat != null) {
                  if (isFarmer && (framedCat == AbstractTribalEntity.ChestCategory.FOOD || framedCat == AbstractTribalEntity.ChestCategory.SEEDS) && !this.level().getBlockState(pos).is(Blocks.BARREL)) {
                     continue;
                  }
                  Container c = getChestContainer(this.level(), pos);
                  if (c != null && !c.isEmpty()) {
                     for (int i = 0; i < c.getContainerSize(); i++) {
                        ItemStack stack = c.getItem(i);
                        if (isFarmer && !this.level().getBlockState(pos).is(Blocks.BARREL) && (isHarvestCropItem(stack) || isSeedItem(stack))) {
                           continue;
                        }
                        if (isMisplacedItemForCategory(stack, framedCat)) {
                           return new AbstractTribalEntity.ChestTask(pos, framedCat, AbstractTribalEntity.ChestAction.ORGANIZE);
                        }
                     }
                  }
               }
            }
         }

         if (isStorageTime) {
            for (BlockPos pos : chests) {
               AbstractTribalEntity.ChestCategory framedCat = getCategoryFromItemFrame(this.level(), pos);
               if (framedCat != null) {
                  if (isFarmer && (framedCat == AbstractTribalEntity.ChestCategory.FOOD || framedCat == AbstractTribalEntity.ChestCategory.SEEDS) && !this.level().getBlockState(pos).is(Blocks.BARREL)) {
                     continue;
                  }
                  Container c = getChestContainer(this.level(), pos);
                  if (c != null) {
                     return new AbstractTribalEntity.ChestTask(pos, framedCat, AbstractTribalEntity.ChestAction.ORGANIZE);
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public @Nullable BlockPos findBestChestForCategory(List<BlockPos> chests, AbstractTribalEntity.ChestCategory cat) {
      BlockPos bestDesignated = null;
      BlockPos bestMatchingContent = null;
      BlockPos bestEmpty = null;
      boolean preferBarrel = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER
         && (cat == AbstractTribalEntity.ChestCategory.FOOD || cat == AbstractTribalEntity.ChestCategory.SEEDS);

      // Si es Granjera, intentar primero exclusivamente con barriles; si no hay barriles disponibles, usar cofres como fallback
      for (int pass = 0; pass < (preferBarrel ? 2 : 1); pass++) {
         boolean requireBarrel = preferBarrel && pass == 0;
         for (BlockPos pos : chests) {
            if (requireBarrel && !this.level().getBlockState(pos).is(Blocks.BARREL)) {
               continue;
            }

            Container c = getChestContainer(this.level(), pos);
            if (c != null) {
               boolean hasSpace = false;
               boolean hasMatchingItems = false;

               for (int i = 0; i < c.getContainerSize(); i++) {
                  ItemStack slot = c.getItem(i);
                  if (slot.isEmpty()) {
                     hasSpace = true;
                  } else {
                     if (getCategoryForItem(slot) == cat
                        || (preferBarrel && cat == AbstractTribalEntity.ChestCategory.FOOD && isHarvestCropItem(slot))
                        || (preferBarrel && cat == AbstractTribalEntity.ChestCategory.SEEDS && isSeedItem(slot))) {
                        hasMatchingItems = true;
                     }

                     if (slot.getCount() < slot.getMaxStackSize()) {
                        hasSpace = true;
                     }
                  }
               }

               if (hasSpace) {
                  AbstractTribalEntity.ChestCategory purpose = getChestPurpose(this.level(), pos);
                  if (purpose == cat) {
                     if (bestDesignated == null) {
                        bestDesignated = pos;
                     }
                  } else if (purpose == null) {
                     if (c.isEmpty()) {
                        if (bestEmpty == null) {
                           bestEmpty = pos;
                        }
                     } else if (hasMatchingItems && bestMatchingContent == null) {
                        bestMatchingContent = pos;
                     }
                  }
               }
            }
         }
         if (bestDesignated != null || bestMatchingContent != null || bestEmpty != null) {
            break;
         }
      }

      if (bestDesignated != null) {
         return bestDesignated;
      }

      if (bestMatchingContent != null) {
         return bestMatchingContent;
      }

      if (bestEmpty != null) {
         return bestEmpty;
      }

      if (cat == AbstractTribalEntity.ChestCategory.MISC) {
         for (BlockPos pos : chests) {
            AbstractTribalEntity.ChestCategory purpose = getChestPurpose(this.level(), pos);
            if (purpose == null || purpose == AbstractTribalEntity.ChestCategory.MISC) {
               Container c = getChestContainer(this.level(), pos);
               if (c != null) {
                  return pos;
               }
            }
         }
      }

      return null;
   }

   public static void consolidateChestStacks(Container chest) {
      int size = chest.getContainerSize();

      for (int i = 0; i < size; i++) {
         ItemStack stack = chest.getItem(i);
         if (!stack.isEmpty() && stack.getCount() < stack.getMaxStackSize()) {
            for (int j = i + 1; j < size; j++) {
               ItemStack other = chest.getItem(j);
               if (!other.isEmpty() && ItemStack.isSameItemSameComponents(stack, other)) {
                  int canAdd = stack.getMaxStackSize() - stack.getCount();
                  int toMove = Math.min(other.getCount(), canAdd);
                  stack.grow(toMove);
                  other.shrink(toMove);
                  if (other.isEmpty()) {
                     chest.setItem(j, ItemStack.EMPTY);
                  }

                  if (stack.getCount() >= stack.getMaxStackSize()) {
                     break;
                  }
               }
            }
         }
      }

      chest.setChanged();
   }

   public void relocateMisplacedItems(Container chest, BlockPos chestPos, AbstractTribalEntity.ChestCategory chestCat) {
      if (chestCat != null && chestCat != AbstractTribalEntity.ChestCategory.MISC && getCategoryFromItemFrame(this.level(), chestPos) != null) {
         int freeSlots = 0;
         SimpleContainer inv = this.getInventory();

         for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).isEmpty()) {
               freeSlots++;
            }
         }

         if (freeSlots > 0) {
            List<BlockPos> nearbyChests = findNearbyUniqueChests(this.level(), this.blockPosition(), 16, 6);
            int count = 0;

            for (int i = 0; i < chest.getContainerSize() && count < 4 && freeSlots > 0; i++) {
               ItemStack chestStack = chest.getItem(i);
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER
                  && !this.level().getBlockState(chestPos).is(Blocks.BARREL)
                  && (isHarvestCropItem(chestStack) || isSeedItem(chestStack))) {
                  continue; // La Granjera extrae cosechas y semillas solo de barriles
               }
               if (!chestStack.isEmpty() && isMisplacedItemForCategory(chestStack, chestCat)) {
                  AbstractTribalEntity.ChestCategory targetCat = getCategoryForItem(chestStack);
                  if (targetCat != AbstractTribalEntity.ChestCategory.MISC && this.findBestChestForCategory(nearbyChests, targetCat) != null) {
                     ItemStack toMove = chest.removeItem(i, chestStack.getCount());
                     ItemStack leftover = inv.addItem(toMove);
                     if (!leftover.isEmpty()) {
                        addItemToContainer(chest, leftover);
                     } else {
                        count++;
                        freeSlots--;
                     }
                  }
               }
            }

            chest.setChanged();
         }
      }
   }

   public void storeItemsOfCategory(Container chest, AbstractTribalEntity.ChestCategory category) {
      SimpleContainer inv = this.getInventory();
      switch (category) {
         case FOOD:
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
               for (int i = 0; i < inv.getContainerSize(); i++) {
                  ItemStack stack = inv.getItem(i);
                  if (!stack.isEmpty() && isHarvestCropItem(stack)) {
                     int storable = this.getFarmerSurplusForStorage(stack.getItem());
                     if (storable > 0) {
                        int take = Math.min(stack.getCount(), storable);
                        ItemStack storeStack = inv.removeItem(i, take);
                        ItemStack leftover = addItemToContainer(chest, storeStack);
                        int stored = take - leftover.getCount();
                        if (stored > 0) {
                           this.recordFarmerStoreUsed(stack.getItem(), stored);
                        }
                        if (!leftover.isEmpty()) {
                           inv.addItem(leftover);
                           return;
                        }
                     }
                  }
               }
            } else {
               List<AbstractTribalEntity.FoodTypeEntry> foodTypes = this.getFoodTypesInInventory();
               int reserved = 0;
               int keepLimit = this.isStorageAndOrganizationTime() ? 2 : 6;

               for (AbstractTribalEntity.FoodTypeEntry entry : foodTypes) {
                  for (int i = 0; i < inv.getContainerSize(); i++) {
                     ItemStack stack = inv.getItem(i);
                     if (stack.is(entry.item)) {
                        if (reserved < keepLimit) {
                           int toKeep = Math.min(stack.getCount(), keepLimit - reserved);
                           reserved += toKeep;
                           int toStore = stack.getCount() - toKeep;
                           if (toStore > 0) {
                              ItemStack storeStack = inv.removeItem(i, toStore);
                              ItemStack leftover = addItemToContainer(chest, storeStack);
                              if (!leftover.isEmpty()) {
                                 inv.addItem(leftover);
                                 return;
                              }
                           }
                        } else {
                           ItemStack storeStack = inv.removeItem(i, stack.getCount());
                           ItemStack leftover = addItemToContainer(chest, storeStack);
                           if (!leftover.isEmpty()) {
                              inv.addItem(leftover);
                              return;
                           }
                        }
                     }
                  }
               }

               for (int i = 0; i < inv.getContainerSize(); i++) {
                  ItemStack stack = inv.getItem(i);
                  if (stack.is(Items.WHEAT) || this.isStorageAndOrganizationTime() && isRawMeat(stack)) {
                     ItemStack storeStack = inv.removeItem(i, stack.getCount());
                     ItemStack leftover = addItemToContainer(chest, storeStack);
                     if (!leftover.isEmpty()) {
                        inv.addItem(leftover);
                        return;
                     }
                  }
               }
            }
            break;
         case SEEDS: {
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
               for (int i = 0; i < inv.getContainerSize(); i++) {
                  ItemStack stack = inv.getItem(i);
                  if (!stack.isEmpty() && isSeedItem(stack)) {
                     int storable = this.getFarmerSurplusForStorage(stack.getItem());
                     if (storable > 0) {
                        int take = Math.min(stack.getCount(), storable);
                        ItemStack storeStack = inv.removeItem(i, take);
                        ItemStack leftover = addItemToContainer(chest, storeStack);
                        int stored = take - leftover.getCount();
                        if (stored > 0) {
                           this.recordFarmerStoreUsed(stack.getItem(), stored);
                        }
                        if (!leftover.isEmpty()) {
                           inv.addItem(leftover);
                           return;
                        }
                     }
                  }
               }
            } else {
               int toKeep = 0;
               int kept = 0;

               for (int i = 0; i < inv.getContainerSize(); i++) {
                  ItemStack stack = inv.getItem(i);
                  if (isPureSeed(stack)) {
                     if (kept < toKeep) {
                        int keepAmount = Math.min(stack.getCount(), toKeep - kept);
                        kept += keepAmount;
                        int storeAmount = stack.getCount() - keepAmount;
                        if (storeAmount > 0) {
                           ItemStack storeStack = inv.removeItem(i, storeAmount);
                           ItemStack leftover = addItemToContainer(chest, storeStack);
                           if (!leftover.isEmpty()) {
                              inv.addItem(leftover);
                              return;
                           }
                        }
                     } else {
                        ItemStack storeStack = inv.removeItem(i, stack.getCount());
                        ItemStack leftover = addItemToContainer(chest, storeStack);
                        if (!leftover.isEmpty()) {
                           inv.addItem(leftover);
                           return;
                        }
                     }
                  }
               }
            }
            break;
         }
         case TERRAIN:
            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack stack = inv.getItem(i);
               if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.TERRAIN) {
                  ItemStack storeStack = inv.removeItem(i, stack.getCount());
                  ItemStack leftover = addItemToContainer(chest, storeStack);
                  if (!leftover.isEmpty()) {
                     inv.addItem(leftover);
                     return;
                  }
               }
            }
            break;
         case BUILDING:
            boolean isFarmerBuilding = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack stack = inv.getItem(i);
               if (isFarmerBuilding && isHarvestCropItem(stack)) {
                  continue;
               }
               if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.BUILDING) {
                  ItemStack storeStack = inv.removeItem(i, stack.getCount());
                  ItemStack leftover = addItemToContainer(chest, storeStack);
                  if (!leftover.isEmpty()) {
                     inv.addItem(leftover);
                     return;
                  }
               }
            }
            break;
         case MINERALS:
            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack stack = inv.getItem(i);
               if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.MINERALS) {
                  ItemStack storeStack = inv.removeItem(i, stack.getCount());
                  ItemStack leftover = addItemToContainer(chest, storeStack);
                  if (!leftover.isEmpty()) {
                     inv.addItem(leftover);
                     return;
                  }
               }
            }
            break;
         case MEDICAL: {
            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack stack = inv.getItem(i);
               if (getCategoryForItem(stack) == AbstractTribalEntity.ChestCategory.MEDICAL) {
                  int toKeep = !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE) ? 2 : 1;
                  if (stack.getCount() > toKeep) {
                     ItemStack storeStack = inv.removeItem(i, stack.getCount() - toKeep);
                     ItemStack leftover = addItemToContainer(chest, storeStack);
                     if (!leftover.isEmpty()) {
                        inv.addItem(leftover);
                        return;
                     }
                  }
               }
            }
            break;
         }
         case MISC:
            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack stack = inv.getItem(i);
               if (!stack.isEmpty() && !this.isEssentialPersonalItem(stack)) {
                  ItemStack storeStack = inv.removeItem(i, stack.getCount());
                  ItemStack leftover = addItemToContainer(chest, storeStack);
                  if (!leftover.isEmpty()) {
                     inv.addItem(leftover);
                     return;
                  }
               }
            }
      }

      chest.setChanged();
   }

   public void performCategorizedChestOperations(Container container, AbstractTribalEntity.ChestTask task) {
      boolean isFarmer = this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;
      boolean isBarrel = this.level().getBlockState(task.chestPos).is(Blocks.BARREL);
      switch (task.action) {
         case RESTOCK_FOOD: {
            int targetTotal = 8;
            int current = this.getTotalFoodCount();

            for (int i = 0; i < container.getContainerSize() && current < targetTotal; i++) {
               ItemStack stack = container.getItem(i);
               if (isFarmer && !isBarrel && (isHarvestCropItem(stack) || isSeedItem(stack))) {
                  continue; // La Granjera extrae cosechas y semillas solo de barriles
               }
               if (stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)) {
                  int needed = targetTotal - current;
                  int take = Math.min(stack.getCount(), needed);
                  ItemStack extracted = container.removeItem(i, take);
                  current += take;
                  ItemStack leftover = this.inventory.addItem(extracted);
                  if (!leftover.isEmpty()) {
                     addItemToContainer(container, leftover);
                     break;
                  }
               }
            }

            consolidateChestStacks(container);
            break;
         }
         case RESTOCK_SEEDS: {
            int targetTotal = 16;
            int current = this.getSeedCount();

            for (int i = 0; i < container.getContainerSize() && current < targetTotal; i++) {
               ItemStack stack = container.getItem(i);
               if (isPlantableSeed(stack) || (isFarmer && isSeedItem(stack))) {
                  int needed = targetTotal - current;
                  int take = Math.min(stack.getCount(), needed);
                  ItemStack extracted = container.removeItem(i, take);
                  current += take;
                  ItemStack leftover = this.inventory.addItem(extracted);
                  if (!leftover.isEmpty()) {
                     addItemToContainer(container, leftover);
                     break;
                  }
               }
            }

            consolidateChestStacks(container);
            break;
         }
         case RESTOCK_ARROWS: {
            int targetTotal = 16;
            int current = this.getInventoryArrowCount();

            for (int i = 0; i < container.getContainerSize() && current < targetTotal; i++) {
               ItemStack stack = container.getItem(i);
               if (stack.is(ItemTags.ARROWS)) {
                  int needed = targetTotal - current;
                  int take = Math.min(stack.getCount(), needed);
                  ItemStack extracted = container.removeItem(i, take);
                  current += take;
                  ItemStack leftover = this.inventory.addItem(extracted);
                  if (!leftover.isEmpty()) {
                     addItemToContainer(container, leftover);
                     break;
                  }
               }
            }

            consolidateChestStacks(container);
            break;
         }
         case RESTOCK_EQUIPMENT: {
            EquipmentSlot[] taken = ARMOR_SLOTS;
            int bestChestSlot = ARMOR_SLOTS.length;

            for (int currentTier = 0; currentTier < bestChestSlot; currentTier++) {
               EquipmentSlot slot = taken[currentTier];
               ItemStack current = this.getItemBySlot(slot);
               double currentRating = this.getArmorRating(current, slot);
               int bestChestSlotx = -1;
               double bestRating = currentRating;

               for (int i = 0; i < container.getContainerSize(); i++) {
                  ItemStack cand = container.getItem(i);
                  if (!cand.isEmpty() && this.isEquipmentAllowedByTribeTier(cand) && this.fitsArmorSlot(cand, slot)) {
                     double r = this.getArmorRating(cand, slot);
                     if (r > bestRating) {
                        bestRating = r;
                        bestChestSlotx = i;
                     }
                  }
               }

               if (bestChestSlotx != -1) {
                  ItemStack takenx = container.removeItem(bestChestSlotx, 1);
                  this.setItemSlot(slot, takenx);
                  this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                  if (!current.isEmpty()) {
                     addItemToContainer(container, current);
                  }
               }
            }

            if (this.isDefender()) {
               double currentRating = isWeapon(this.getMainHandItem()) ? this.evaluateWeaponRating(this.getMainHandItem()) : -1.0;
               bestChestSlot = -1;
               double bestRating = currentRating;

               for (int i = 0; i < container.getContainerSize(); i++) {
                  ItemStack cand = container.getItem(i);
                  if (!cand.isEmpty() && this.isEquipmentAllowedByTribeTier(cand) && isWeapon(cand)) {
                     double r = this.evaluateWeaponRating(cand);
                     if (r > bestRating) {
                        bestRating = r;
                        bestChestSlot = i;
                     }
                  }
               }

               if (bestChestSlot != -1) {
                  ItemStack currentWeapon = this.getMainHandItem();
                  ItemStack takenx = container.removeItem(bestChestSlot, 1);
                  this.setItemSlot(EquipmentSlot.MAINHAND, takenx);
                  this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                  if (!currentWeapon.isEmpty()) {
                     addItemToContainer(container, currentWeapon);
                  }
               }
            } else if (!this.isMagicUser()) {
               int bestChestSlotx = -1;
               int currentTier = getItemEquipmentTier(this.getMainHandItem());

               for (int i = 0; i < container.getContainerSize(); i++) {
                  ItemStack cand = container.getItem(i);
                  if (!cand.isEmpty() && this.isEquipmentAllowedByTribeTier(cand) && this.isAppropriateToolForProfession(cand)) {
                     int candTier = getItemEquipmentTier(cand);
                     if (candTier > currentTier) {
                        currentTier = candTier;
                        bestChestSlotx = i;
                     }
                  }
               }

               if (bestChestSlotx != -1) {
                  ItemStack currentTool = this.getMainHandItem();
                  ItemStack takenx = container.removeItem(bestChestSlotx, 1);
                  this.setItemSlot(EquipmentSlot.MAINHAND, takenx);
                  this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                  if (!currentTool.isEmpty()) {
                     addItemToContainer(container, currentTool);
                  }
               }
            }

            consolidateChestStacks(container);
            break;
         }
         case STORE:
            if (container.isEmpty() && getChestPurpose(this.level(), task.chestPos) == null) {
               setChestPurpose(this.level(), task.chestPos, task.category);
            }

            this.storeItemsOfCategory(container, task.category);
            consolidateChestStacks(container);
            this.relocateMisplacedItems(container, task.chestPos, task.category);
            if (task.category == AbstractTribalEntity.ChestCategory.FOOD) {
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER || this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER
                  )
                {
                  this.addProfessionXP(10);
               }
            } else if (task.category == AbstractTribalEntity.ChestCategory.BUILDING) {
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.CARPENTER) {
                  this.addProfessionXP(10);
               }
            } else if (task.category == AbstractTribalEntity.ChestCategory.SEEDS) {
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
                  this.addProfessionXP(5);
               }
            } else if (task.category == AbstractTribalEntity.ChestCategory.MISC && this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER) {
               this.addProfessionXP(5);
            }
            break;
         case ORGANIZE:
            consolidateChestStacks(container);
            AbstractTribalEntity.ChestCategory framedPurpose = getCategoryFromItemFrame(this.level(), task.chestPos);
            if (framedPurpose != null) {
               this.relocateMisplacedItems(container, task.chestPos, framedPurpose);
            }
      }

      container.setChanged();
   }

   public boolean needsFoodRestock() {
      return this.getTotalFoodCount() <= 1;
   }

   public AbstractTribalEntity.ChestCategory getNextChestCategoryNeeded() {
      AbstractTribalEntity.ChestTask task = this.findBestChestTask();
      return task != null ? task.category : null;
   }

   public boolean needsChestInteraction() {
      return this.findBestChestTask() != null;
   }

   public static ItemStack getMatchingPlanksForWood(BlockState logState, int count) {
      if (logState == null) {
         return new ItemStack(Items.OAK_PLANKS, count);
      } else {
         String name = logState.getBlock().getDescriptionId().toLowerCase();
         if (name.contains("birch")) {
            return new ItemStack(Items.BIRCH_PLANKS, count);
         } else if (name.contains("spruce")) {
            return new ItemStack(Items.SPRUCE_PLANKS, count);
         } else if (name.contains("jungle")) {
            return new ItemStack(Items.JUNGLE_PLANKS, count);
         } else if (name.contains("acacia")) {
            return new ItemStack(Items.ACACIA_PLANKS, count);
         } else if (name.contains("dark_oak")) {
            return new ItemStack(Items.DARK_OAK_PLANKS, count);
         } else if (name.contains("cherry")) {
            return new ItemStack(Items.CHERRY_PLANKS, count);
         } else if (name.contains("mangrove")) {
            return new ItemStack(Items.MANGROVE_PLANKS, count);
         } else if (name.contains("bamboo")) {
            return new ItemStack(Items.BAMBOO_PLANKS, count);
         } else if (name.contains("crimson")) {
            return new ItemStack(Items.CRIMSON_PLANKS, count);
         } else {
            return name.contains("warped") ? new ItemStack(Items.WARPED_PLANKS, count) : new ItemStack(Items.OAK_PLANKS, count);
         }
      }
   }

   public static ItemStack getMatchingPlanksForWood(ItemStack logStack, int count) {
      if (logStack.isEmpty()) {
         return new ItemStack(Items.OAK_PLANKS, count);
      } else {
         String name = logStack.getItem().getDescriptionId().toLowerCase();
         if (name.contains("birch")) {
            return new ItemStack(Items.BIRCH_PLANKS, count);
         } else if (name.contains("spruce")) {
            return new ItemStack(Items.SPRUCE_PLANKS, count);
         } else if (name.contains("jungle")) {
            return new ItemStack(Items.JUNGLE_PLANKS, count);
         } else if (name.contains("acacia")) {
            return new ItemStack(Items.ACACIA_PLANKS, count);
         } else if (name.contains("dark_oak")) {
            return new ItemStack(Items.DARK_OAK_PLANKS, count);
         } else if (name.contains("cherry")) {
            return new ItemStack(Items.CHERRY_PLANKS, count);
         } else if (name.contains("mangrove")) {
            return new ItemStack(Items.MANGROVE_PLANKS, count);
         } else if (name.contains("bamboo")) {
            return new ItemStack(Items.BAMBOO_PLANKS, count);
         } else if (name.contains("crimson")) {
            return new ItemStack(Items.CRIMSON_PLANKS, count);
         } else {
            return name.contains("warped") ? new ItemStack(Items.WARPED_PLANKS, count) : new ItemStack(Items.OAK_PLANKS, count);
         }
      }
   }

   public static ItemStack addItemToContainer(Container target, ItemStack stack) {
      if (stack.isEmpty()) {
         return ItemStack.EMPTY;
      }

      int size = target.getContainerSize();

      for (int i = 0; i < size; i++) {
         ItemStack existing = target.getItem(i);
         if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(stack, existing)) {
            int max = Math.min(target.getMaxStackSize(), existing.getMaxStackSize());
            int canAdd = max - existing.getCount();
            if (canAdd > 0) {
               int toAdd = Math.min(stack.getCount(), canAdd);
               existing.grow(toAdd);
               stack.shrink(toAdd);
               target.setChanged();
               if (stack.isEmpty()) {
                  return ItemStack.EMPTY;
               }
            }
         }
      }

      for (int i = 0; i < size; i++) {
         ItemStack existing = target.getItem(i);
         if (existing.isEmpty() && target.canPlaceItem(i, stack)) {
            int max = Math.min(target.getMaxStackSize(), stack.getMaxStackSize());
            int toAdd = Math.min(stack.getCount(), max);
            ItemStack newStack = stack.copy();
            newStack.setCount(toAdd);
            stack.shrink(toAdd);
            target.setItem(i, newStack);
            target.setChanged();
            if (stack.isEmpty()) {
               return ItemStack.EMPTY;
            }
         }
      }

      return stack;
   }

   public void autoEquipArmorAndWeapons() {
      if (!this.level().isClientSide() && !this.isSleeping()) {
         this.autoEquipArmor();
      }
   }

   public void autoEquipArmor() {
      if (!this.level().isClientSide() && !this.isSleeping() && !this.needsArmorRetrieval && (!this.isSleepTime() || !this.hasAssignedBed())) {
         EquipmentSlot[] var4 = ARMOR_SLOTS;
         int var3 = ARMOR_SLOTS.length;

         for (int var2 = 0; var2 < var3; var2++) {
            EquipmentSlot slot = var4[var2];
            ItemStack current = this.getItemBySlot(slot);
            if (!current.isEmpty() && !this.isEquipmentAllowedByTribeTier(current)) {
               this.setItemSlot(slot, ItemStack.EMPTY);
               ItemStack leftover = this.inventory.addItem(current);
               Level bestInvIndex;
               if (!leftover.isEmpty() && (bestInvIndex = this.level()) instanceof ServerLevel) {
                  ServerLevel sl = (ServerLevel)bestInvIndex;
                  this.spawnAtLocation(sl, leftover);
               }

               current = ItemStack.EMPTY;
            }

            double currentRating = this.getArmorRating(current, slot);
            int bestInvIndex = -1;
            double bestRating = currentRating;

            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
               ItemStack candidate = this.inventory.getItem(i);
               if (!candidate.isEmpty() && this.isEquipmentAllowedByTribeTier(candidate) && this.fitsArmorSlot(candidate, slot)) {
                  double rating = this.getArmorRating(candidate, slot);
                  if (rating > bestRating) {
                     bestRating = rating;
                     bestInvIndex = i;
                  }
               }
            }

            if (bestInvIndex != -1) {
               ItemStack newArmor = this.inventory.removeItem(bestInvIndex, 1);
               if (!current.isEmpty()) {
                  ItemStack leftover = this.inventory.addItem(current);
                  Level var14;
                  if (!leftover.isEmpty() && (var14 = this.level()) instanceof ServerLevel) {
                     ServerLevel serverLevel = (ServerLevel)var14;
                     this.spawnAtLocation(serverLevel, leftover);
                  }
               }

               this.setItemSlot(slot, newArmor);
               Equippable eq = (Equippable)newArmor.get(DataComponents.EQUIPPABLE);
               if (eq != null && eq.equipSound() != null) {
                  this.playSound((SoundEvent)eq.equipSound().value(), 1.0F, 1.0F);
               }
            }
         }
      }
   }

   public boolean fitsArmorSlot(ItemStack stack, EquipmentSlot slot) {
      Equippable equippable = (Equippable)stack.get(DataComponents.EQUIPPABLE);
      if (equippable != null && equippable.slot() == slot) {
         return true;
      } else if (slot == EquipmentSlot.HEAD && stack.is(ItemTags.HEAD_ARMOR)) {
         return true;
      } else if (slot == EquipmentSlot.CHEST && stack.is(ItemTags.CHEST_ARMOR)) {
         return true;
      } else {
         return slot == EquipmentSlot.LEGS && stack.is(ItemTags.LEG_ARMOR) ? true : slot == EquipmentSlot.FEET && stack.is(ItemTags.FOOT_ARMOR);
      }
   }

   public double getArmorRating(ItemStack stack, EquipmentSlot slot) {
      if (stack.isEmpty()) {
         return -1.0;
      }

      double[] rating = new double[]{0.0};
      stack.forEachModifier(slot, (attrHolder, modifier) -> {
         if (attrHolder.equals(Attributes.ARMOR)) {
            rating[0] += modifier.amount();
         } else if (attrHolder.equals(Attributes.ARMOR_TOUGHNESS)) {
            rating[0] += modifier.amount() * 0.5;
         }
      });
      return rating[0];
   }

   public void unequipWeapon() {
      ItemStack current = this.getMainHandItem();
      if (!current.isEmpty()) {
         ItemStack leftover = this.inventory.addItem(current);
         if (leftover.isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
         } else {
            this.setItemSlot(EquipmentSlot.MAINHAND, leftover);
         }
      }
   }

   public void unequipShield() {
      ItemStack current = this.getOffhandItem();
      if (!current.isEmpty()) {
         ItemStack leftover = this.inventory.addItem(current);
         if (leftover.isEmpty()) {
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         } else {
            this.setItemSlot(EquipmentSlot.OFFHAND, leftover);
         }
      }
   }

   public void unequipHands() {
      if (this.isUsingItem()) {
         this.stopUsingItem();
      }

      this.unequipWeapon();
      this.unequipShield();
   }

   public void equipBestWeapon() {
      if (!this.isMagicUser()) {
         ItemStack current = this.getMainHandItem();
         double currentRating = isWeapon(current) ? this.evaluateWeaponRating(current) : -1.0;
         int bestInvIndex = -1;
         double bestRating = currentRating;

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (!candidate.isEmpty() && isWeapon(candidate)) {
               double rating = this.evaluateWeaponRating(candidate);
               if (rating > bestRating) {
                  bestRating = rating;
                  bestInvIndex = i;
               }
            }
         }

         if (bestInvIndex != -1) {
            ItemStack newWeapon = this.inventory.removeItem(bestInvIndex, 1);
            if (!current.isEmpty()) {
               ItemStack leftover = this.inventory.addItem(current);
               Level var10;
               if (!leftover.isEmpty() && (var10 = this.level()) instanceof ServerLevel) {
                  ServerLevel serverLevel = (ServerLevel)var10;
                  this.spawnAtLocation(serverLevel, leftover);
               }
            }

            this.setItemSlot(EquipmentSlot.MAINHAND, newWeapon);
            this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         } else if (currentRating < 0.0 && !current.isEmpty()) {
            this.unequipWeapon();
         }
      }
   }

   public void equipShieldFromInventory() {
      if (!this.isMagicUser() && !isShield(this.getOffhandItem())) {
         if (!this.getOffhandItem().isEmpty()) {
            this.unequipShield();
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (isShield(candidate)) {
               ItemStack shield = this.inventory.removeItem(i, 1);
               this.setItemSlot(EquipmentSlot.OFFHAND, shield);
               this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
               return;
            }
         }
      }
   }

   public void equipHoeForHarvesting() {
      if (this.isMagicUser()) {
         this.unequipHands();
      } else {
         this.unequipShield();
         if (!isHoe(this.getMainHandItem())) {
            int bestIndex = -1;
            double bestRating = -1.0;

            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
               ItemStack candidate = this.inventory.getItem(i);
               if (isHoe(candidate)) {
                  double rating = this.evaluateHoeRating(candidate);
                  if (rating > bestRating) {
                     bestRating = rating;
                     bestIndex = i;
                  }
               }
            }

            if (bestIndex != -1) {
               this.unequipWeapon();
               ItemStack hoe = this.inventory.removeItem(bestIndex, 1);
               this.setItemSlot(EquipmentSlot.MAINHAND, hoe);
               this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
            } else {
               this.unequipWeapon();
            }
         }
      }
   }

   private double evaluateHoeRating(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      } else if (stack.is(Items.NETHERITE_HOE)) {
         return 6.0;
      } else if (stack.is(Items.DIAMOND_HOE)) {
         return 5.0;
      } else if (stack.is(Items.IRON_HOE)) {
         return 4.0;
      } else if (stack.is(Items.GOLDEN_HOE)) {
         return 3.0;
      } else if (stack.is(Items.STONE_HOE)) {
         return 2.0;
      } else {
         return stack.is(Items.WOODEN_HOE) ? 1.0 : 1.0;
      }
   }

   public void equipForCombat(boolean allowShield) {
      if (this.isMagicUser()) {
         this.unequipHands();
      } else {
         this.equipBestWeapon();
         if (this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD) {
            this.equipShieldFromInventory();
         } else if (this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT) {
            this.unequipShield();
         } else if (allowShield) {
            this.equipShieldFromInventory();
         } else {
            this.unequipShield();
         }
      }
   }

   public static boolean isShield(ItemStack stack) {
      return stack.isEmpty() ? false : stack.getItem() instanceof ShieldItem || stack.is(Items.SHIELD);
   }

   public static boolean isHoe(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.HOES);
   }

   public boolean hasWeaponInInventory() {
      if (isWeapon(this.getMainHandItem())) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (isWeapon(this.inventory.getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public boolean hasShieldInInventory() {
      if (isShield(this.getOffhandItem())) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (isShield(this.inventory.getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public boolean hasHoeInInventory() {
      if (isHoe(this.getMainHandItem())) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (isHoe(this.inventory.getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public static boolean isFoodAnimal(LivingEntity entity) {
      return entity instanceof Cow || entity instanceof Pig || entity instanceof Chicken || entity instanceof Sheep || entity instanceof Rabbit;
   }

   public boolean isHunting() {
      LivingEntity target = this.getTarget();
      return target != null && target.isAlive() && target instanceof Animal && isFoodAnimal(target) && this.getLastHurtByMob() != target;
   }

   public boolean isThreatened() {
      if (this.isStaringAtBaculo || this.isApproachingBaculo) {
         return false;
      }

      if (this.isInPowerStruggle()) {
         return true;
      }

      LivingEntity target = this.getTarget();
      if (target != null && target.isAlive()) {
         if (target instanceof AbstractTribalEntity otherKobold) {
            if (this.canFightKobold(otherKobold)) {
               return true;
            }
         } else if (!this.isHunting()) {
            return true;
         }
      }

      LivingEntity hurtBy = this.getLastHurtByMob();
      if (hurtBy != null && hurtBy.isAlive()) {
         if (hurtBy instanceof AbstractTribalEntity otherKobold) {
            if (this.canFightKobold(otherKobold)) {
               return true;
            }
         } else if (this.tickCount - this.getLastHurtByMobTimestamp() < 100) {
            return true;
         }
      }

      return false;
   }

   public double evaluateWeaponRating(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      }

      if (!this.isEquipmentAllowedByTribeTier(stack)) {
         return -100.0;
      }

      AbstractTribalEntity.KoboldProfession prof = this.getProfession();
      if (prof == AbstractTribalEntity.KoboldProfession.GUARD) {
         if (isRangedWeapon(stack)) {
            return -100.0;
         }

         if (this.getProfessionTier() >= 3) {
            AbstractTribalEntity.WeaponSpecialty spec = this.getWeaponSpecialty();

            boolean matches = switch (spec) {
               case SWORD -> isSword(stack);
               case AXE -> isAxe(stack);
               case SPEAR -> isSpear(stack) && !isTrident(stack);
               case MACE -> isMace(stack);
               case TRIDENT -> isTrident(stack);
            };
            if (matches) {
               return 25.0 + this.getWeaponDamage(stack);
            }
         }
      }

      if (prof == AbstractTribalEntity.KoboldProfession.VIGILANT) {
         if (!isRangedWeapon(stack)) {
            return -100.0;
         } else if (this.hasArrows()) {
            return 10.0;
         } else {
            return this.getTarget() != null ? -1.0 : 3.0;
         }
      } else if (prof == AbstractTribalEntity.KoboldProfession.HUNTER) {
         if (isRangedWeapon(stack)) {
            if (this.hasArrows()) {
               return stack.getItem() instanceof CrossbowItem ? 21.0 : 20.0;
            }
            return this.getTarget() != null ? -1.0 : 2.0;
         } else if (isAxe(stack)) {
            return 10.0 + this.getWeaponDamage(stack);
         } else {
            return 1.0 + this.getWeaponDamage(stack);
         }
      } else if (isRangedWeapon(stack)) {
         if (this.hasArrows()) {
            return 8.5;
         } else {
            return this.getTarget() != null ? -1.0 : 2.0;
         }
      } else if (isMace(stack)) {
         return 8.0 + this.getWeaponDamage(stack);
      } else if (isSpear(stack)) {
         return 7.5 + this.getWeaponDamage(stack);
      } else if (!stack.is(ItemTags.SWORDS) && !stack.is(ItemTags.AXES)) {
         double dmg = this.getWeaponDamage(stack);
         return dmg > 1.0 ? dmg : 0.0;
      } else {
         return 5.0 + this.getWeaponDamage(stack);
      }
   }

   public static boolean isSword(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.SWORDS);
   }

   public static boolean isAxe(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.AXES);
   }

   public static boolean isPickaxe(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.PICKAXES);
   }

   public static boolean isShovel(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.SHOVELS);
   }

   public static boolean isMeleeWeapon(ItemStack stack) {
      return stack.isEmpty() ? true : !isRangedWeapon(stack) && (isWeapon(stack) || stack.is(ItemTags.HOES));
   }

   public static ItemStack getCookedResult(ItemStack raw) {
      if (raw.is(Items.BEEF)) {
         return new ItemStack(Items.COOKED_BEEF);
      } else if (raw.is(Items.PORKCHOP)) {
         return new ItemStack(Items.COOKED_PORKCHOP);
      } else if (raw.is(Items.CHICKEN)) {
         return new ItemStack(Items.COOKED_CHICKEN);
      } else if (raw.is(Items.MUTTON)) {
         return new ItemStack(Items.COOKED_MUTTON);
      } else if (raw.is(Items.RABBIT)) {
         return new ItemStack(Items.COOKED_RABBIT);
      } else if (raw.is(Items.COD)) {
         return new ItemStack(Items.COOKED_COD);
      } else {
         return raw.is(Items.SALMON) ? new ItemStack(Items.COOKED_SALMON) : ItemStack.EMPTY;
      }
   }

   public static boolean isRawMeat(ItemStack stack) {
      return !getCookedResult(stack).isEmpty();
   }

   public boolean hasRawMeatInInventory() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (isRawMeat(this.inventory.getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public boolean isInventoryFullOfMeat() {
      int rawMeatCount = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isRawMeat(stack)) {
            rawMeatCount += stack.getCount();
         }
      }

      return rawMeatCount >= 16;
   }

   public boolean cookOneRawMeat() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (!stack.isEmpty() && isRawMeat(stack)) {
            ItemStack cooked = getCookedResult(stack);
            stack.shrink(1);
            int tier = this.getProfessionTier();
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER) {
               this.addProfessionXP(2);
               float doubleMeatChance = tier >= 4 ? 0.6F : (tier == 3 ? 0.4F : (tier == 2 ? 0.25F : 0.0F));
               if (doubleMeatChance > 0.0F && this.random.nextFloat() < doubleMeatChance) {
                  cooked.grow(1);
               }

               if (tier >= 4 && this.random.nextFloat() < 0.1F) {
                  ItemStack feastBonus = new ItemStack(Items.GOLDEN_CARROT, 1);
                  ItemStack feastLeftover = this.inventory.addItem(feastBonus);
                  if (!feastLeftover.isEmpty() && this.level() instanceof ServerLevel sl) {
                     this.spawnAtLocation(sl, feastLeftover);
                  }
               }
            }

            ItemStack remaining = this.inventory.addItem(cooked);
            Level var6;
            if (!remaining.isEmpty() && (var6 = this.level()) instanceof ServerLevel) {
               ServerLevel serverLevel = (ServerLevel)var6;
               this.spawnAtLocation(serverLevel, remaining);
            }

            return true;
         }
      }

      return false;
   }

   public static boolean isTrident(ItemStack stack) {
      return stack.isEmpty() ? false : stack.getItem() instanceof TridentItem || stack.getItem().getDescriptionId().toLowerCase().contains("trident");
   }

   public static boolean isWeapon(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : isRangedWeapon(stack) || isMace(stack) || isSpear(stack) || isTrident(stack) || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES);
   }

   public static boolean isRangedWeapon(ItemStack stack) {
      return stack.isEmpty() ? false : stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
   }

   public static boolean isMace(ItemStack stack) {
      return stack.isEmpty() ? false : stack.getItem() instanceof MaceItem || stack.is(ItemTags.MACE_ENCHANTABLE);
   }

   public static boolean isSpear(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else if (!stack.has(DataComponents.KINETIC_WEAPON) && !stack.is(ItemTags.SPEARS) && !(stack.getItem() instanceof TridentItem)) {
         String id = stack.getItem().getDescriptionId().toLowerCase();
         return id.contains("spear") || id.contains("trident") || id.contains("lance") || id.contains("lanza");
      } else {
         return true;
      }
   }

   public double getWeaponDamage(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      }

      double[] dmg = new double[]{0.0};
      stack.forEachModifier(EquipmentSlot.MAINHAND, (attrHolder, modifier) -> {
         if (attrHolder.equals(Attributes.ATTACK_DAMAGE)) {
            dmg[0] += modifier.amount();
         }
      });
      return dmg[0];
   }

   public boolean hasArrows() {
      return this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT ? true : this.hasPhysicalArrows();
   }

   public boolean hasPhysicalArrows() {
      if (this.getOffhandItem().is(ItemTags.ARROWS)) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.ARROWS)) {
            return true;
         }
      }

      return false;
   }

   public boolean hasRangedWeapon() {
      if (isRangedWeapon(this.getMainHandItem())) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         if (isRangedWeapon(this.inventory.getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public ItemStack consumeOneArrow() {
      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER && this.hasArrows()) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.3F : (tier == 2 ? 0.15F : 0.0F));
         if (saveChance > 0.0F && this.random.nextFloat() < saveChance) {
            return new ItemStack(Items.ARROW);
         }
      }

      if (this.getOffhandItem().is(ItemTags.ARROWS)) {
         ItemStack off = this.getOffhandItem();
         ItemStack res = off.split(1);
         if (off.isEmpty()) {
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         }

         return res;
      } else {
         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (stack.is(ItemTags.ARROWS)) {
               return this.inventory.removeItem(i, 1);
            }
         }

         return this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT ? new ItemStack(Items.ARROW) : ItemStack.EMPTY;
      }
   }

   public SimpleContainer getInventory() {
      return this.inventory;
   }

   public static boolean isCookedMeat(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.is(Items.COOKED_BEEF)
            || stack.is(Items.COOKED_PORKCHOP)
            || stack.is(Items.COOKED_CHICKEN)
            || stack.is(Items.COOKED_MUTTON)
            || stack.is(Items.COOKED_RABBIT)
            || stack.is(Items.COOKED_COD)
            || stack.is(Items.COOKED_SALMON);
   }

   public static boolean isAnimalProduct(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.is(ItemTags.WOOL)
            || stack.is(Items.LEATHER)
            || stack.is(Items.FEATHER)
            || stack.is(Items.EGG)
            || stack.is(Items.RABBIT_HIDE)
            || stack.is(Items.RABBIT_FOOT)
            || stack.is(Items.BONE)
            || stack.is(Items.STRING)
            || stack.is(Items.GOAT_HORN);
   }

   public static boolean isHarvestCropItem(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.is(Items.WHEAT)
            || stack.is(Items.CARROT)
            || stack.is(Items.POTATO)
            || stack.is(Items.BEETROOT)
            || stack.is(Items.SWEET_BERRIES)
            || stack.is(Items.GLOW_BERRIES)
            || stack.is(Items.MELON_SLICE)
            || stack.is(Items.MELON)
            || stack.is(Items.PUMPKIN)
            || stack.is(Items.COCOA_BEANS)
            || stack.is(Items.NETHER_WART);
   }

   public static boolean isSeedItem(ItemStack stack) {
      return stack.isEmpty() ? false : isPureSeed(stack) || isPlantableSeed(stack) || stack.is(Items.TORCHFLOWER_SEEDS) || stack.is(Items.PITCHER_POD);
   }

   public static boolean isArrowItem(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.ARROWS);
   }

   public static boolean isReadyToEatFood(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.has(DataComponents.FOOD)
            && !isRawMeat(stack)
            && !stack.is(Items.ROTTEN_FLESH)
            && !stack.is(Items.SPIDER_EYE)
            && !stack.is(Items.POISONOUS_POTATO)
            && !stack.is(Items.PUFFERFISH);
   }

   public static boolean isJunkItem(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      Item var2;
      if ((var2 = stack.getItem()) instanceof BlockItem) {
         BlockItem bi = (BlockItem)var2;
         Block b = bi.getBlock();
         if (isTerrainBlock(b) || b.defaultBlockState().is(BlockTags.FLOWERS)) {
            return true;
         }
      }

      return !stack.is(ItemTags.SAPLINGS)
            && !stack.is(ItemTags.LEAVES)
            && !stack.is(Items.SEAGRASS)
            && !stack.is(Items.KELP)
            && !stack.is(Items.SHORT_GRASS)
            && !stack.is(Items.TALL_GRASS)
            && !stack.is(Items.FERN)
            && !stack.is(Items.LARGE_FERN)
            && !stack.is(Items.DEAD_BUSH)
            && !stack.is(Items.VINE)
         ? stack.is(Items.POISONOUS_POTATO) || stack.is(Items.PUFFERFISH)
         : true;
   }

   public static boolean isEnemyLoot(ItemStack stack) {
      return stack.isEmpty()
         ? false
         : stack.is(Items.ROTTEN_FLESH)
            || stack.is(Items.BONE)
            || stack.is(Items.GUNPOWDER)
            || stack.is(Items.SPIDER_EYE)
            || stack.is(Items.STRING)
            || stack.is(Items.SLIME_BALL)
            || stack.is(Items.MAGMA_CREAM)
            || stack.is(Items.ENDER_PEARL)
            || stack.is(Items.BLAZE_ROD)
            || stack.is(Items.GHAST_TEAR)
            || stack.is(Items.PHANTOM_MEMBRANE)
            || stack.is(Items.SHULKER_SHELL)
            || stack.is(Items.TOTEM_OF_UNDYING)
            || stack.is(Items.ARROW)
            || stack.is(Items.SPECTRAL_ARROW)
            || stack.is(Items.TIPPED_ARROW)
            || stack.is(Items.GLOWSTONE_DUST);
   }

   public static boolean isAnyArmor(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      if (stack.has(DataComponents.EQUIPPABLE)) {
         Equippable eq = (Equippable)stack.get(DataComponents.EQUIPPABLE);
         if (eq != null && eq.slot().isArmor()) {
            return true;
         }
      }

      return stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR);
   }

   public static int getItemEquipmentTier(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0;
      }

      Item item = stack.getItem();
      if (item == Items.DIAMOND_SWORD
         || item == Items.DIAMOND_PICKAXE
         || item == Items.DIAMOND_AXE
         || item == Items.DIAMOND_SHOVEL
         || item == Items.DIAMOND_HOE
         || item == Items.DIAMOND_HELMET
         || item == Items.DIAMOND_CHESTPLATE
         || item == Items.DIAMOND_LEGGINGS
         || item == Items.DIAMOND_BOOTS
         || item == Items.NETHERITE_SWORD
         || item == Items.NETHERITE_PICKAXE
         || item == Items.NETHERITE_AXE
         || item == Items.NETHERITE_SHOVEL
         || item == Items.NETHERITE_HOE
         || item == Items.NETHERITE_HELMET
         || item == Items.NETHERITE_CHESTPLATE
         || item == Items.NETHERITE_LEGGINGS
         || item == Items.NETHERITE_BOOTS
         || item == Items.TRIDENT
         || item == Items.MACE) {
         return 4;
      }

      if (item == Items.IRON_SWORD
         || item == Items.IRON_PICKAXE
         || item == Items.IRON_AXE
         || item == Items.IRON_SHOVEL
         || item == Items.IRON_HOE
         || item == Items.IRON_HELMET
         || item == Items.IRON_CHESTPLATE
         || item == Items.IRON_LEGGINGS
         || item == Items.IRON_BOOTS) {
         return 3;
      }

      if (item == Items.COPPER_SWORD
         || item == Items.COPPER_PICKAXE
         || item == Items.COPPER_AXE
         || item == Items.COPPER_SHOVEL
         || item == Items.COPPER_HOE
         || item == Items.COPPER_SPEAR
         || item == Items.COPPER_HELMET
         || item == Items.COPPER_CHESTPLATE
         || item == Items.COPPER_LEGGINGS
         || item == Items.COPPER_BOOTS
         || item == Items.GOLDEN_SWORD
         || item == Items.GOLDEN_PICKAXE
         || item == Items.GOLDEN_AXE
         || item == Items.GOLDEN_SHOVEL
         || item == Items.GOLDEN_HOE
         || item == Items.GOLDEN_HELMET
         || item == Items.GOLDEN_CHESTPLATE
         || item == Items.GOLDEN_LEGGINGS
         || item == Items.GOLDEN_BOOTS
         || item == Items.CHAINMAIL_HELMET
         || item == Items.CHAINMAIL_CHESTPLATE
         || item == Items.CHAINMAIL_LEGGINGS
         || item == Items.CHAINMAIL_BOOTS) {
         return 2;
      }

      if (item != Items.STONE_SWORD
         && item != Items.STONE_PICKAXE
         && item != Items.STONE_AXE
         && item != Items.STONE_SHOVEL
         && item != Items.STONE_HOE
         && item != Items.WOODEN_SWORD
         && item != Items.WOODEN_PICKAXE
         && item != Items.WOODEN_AXE
         && item != Items.WOODEN_SHOVEL
         && item != Items.WOODEN_HOE
         && item != Items.LEATHER_HELMET
         && item != Items.LEATHER_CHESTPLATE
         && item != Items.LEATHER_LEGGINGS
         && item != Items.LEATHER_BOOTS
         && item != Items.BOW
         && item != Items.CROSSBOW
         && item != Items.SHIELD) {
         String path = BuiltInRegistries.ITEM.getKey(item).getPath();
         if (path.contains("netherite") || path.contains("diamond")) {
            return 4;
         } else if (path.contains("iron")) {
            return 3;
         } else if (!path.contains("copper") && !path.contains("gold") && !path.contains("chainmail")) {
            return !path.contains("stone") && !path.contains("wooden") && !path.contains("leather") ? 0 : 1;
         } else {
            return 2;
         }
      } else {
         return 1;
      }
   }

   public boolean isEquipmentAllowedByTribeTier(ItemStack stack) {
      int itemTier = getItemEquipmentTier(stack);
      int allowedTier = Math.max(this.getVillageTier().getLevel(), this.isAnyQueen() ? 1 : this.getProfessionTier());
      return itemTier == 0 ? true : itemTier <= allowedTier;
   }

   public boolean isAppropriateToolForProfession(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      return switch (this.getProfession()) {
         case FARMER -> isHoe(stack);
         default -> isWorkTool(stack);
         case HUNTER -> isAxe(stack);
         case BUILDER -> isPickaxe(stack) || isShovel(stack) || isAxe(stack) || isHoe(stack);
         case CARPENTER -> isAxe(stack);
         case MINER -> isPickaxe(stack) || isShovel(stack);
      };
   }

   public boolean isArmorUpgrade(ItemStack stack) {
      if (!stack.isEmpty() && this.isEquipmentAllowedByTribeTier(stack)) {
         EquipmentSlot[] var5 = ARMOR_SLOTS;
         int var4 = ARMOR_SLOTS.length;

         for (int var3 = 0; var3 < var4; var3++) {
            EquipmentSlot slot = var5[var3];
            if (this.fitsArmorSlot(stack, slot)) {
               double candidateRating = this.getArmorRating(stack, slot);
               double currentRating = this.getArmorRating(this.getItemBySlot(slot), slot);
               if (candidateRating > currentRating) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public int countRawMeatInInventory() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isRawMeat(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public int countReadyFoodInInventory() {
      int count = 0;

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (isReadyToEatFood(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public static boolean isWorkTool(ItemStack stack) {
      return stack.isEmpty() ? false : stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);
   }

   public static boolean isWeaponOrToolOrShield(ItemStack stack) {
      return stack.isEmpty() ? false : isWeapon(stack) || isWorkTool(stack) || isShield(stack);
   }

   public void purgeWeaponsAndToolsForMagicUser() {
      Level var2;
      if (this.isMagicUser() && !this.level().isClientSide() && (var2 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var2;
         if (isWeaponOrToolOrShield(this.getMainHandItem())) {
            ItemStack stack = this.getMainHandItem();
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.spawnAtLocation(sl, stack);
         }

         if (isWeaponOrToolOrShield(this.getOffhandItem())) {
            ItemStack stack = this.getOffhandItem();
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            this.spawnAtLocation(sl, stack);
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isWeaponOrToolOrShield(stack)) {
               this.inventory.setItem(i, ItemStack.EMPTY);
               this.spawnAtLocation(sl, stack);
            }
         }
      }
   }

   public boolean equipBestWorkTool() {
      if (this.isMagicUser()) {
         return false;
      }

      if (!this.getMainHandItem().isEmpty() && isWorkTool(this.getMainHandItem()) && !this.isEquipmentAllowedByTribeTier(this.getMainHandItem())) {
         this.unequipHands();
      }

      if (isWorkTool(this.getMainHandItem()) && this.isEquipmentAllowedByTribeTier(this.getMainHandItem())) {
         return true;
      }

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (!stack.isEmpty() && isWorkTool(stack) && this.isEquipmentAllowedByTribeTier(stack)) {
            ItemStack tool = this.inventory.removeItem(i, 1);
            ItemStack current = this.getMainHandItem();
            if (!current.isEmpty()) {
               ItemStack leftover = this.inventory.addItem(current);
               Level var7;
               if (!leftover.isEmpty() && (var7 = this.level()) instanceof ServerLevel) {
                  ServerLevel sl = (ServerLevel)var7;
                  this.spawnAtLocation(sl, leftover);
               }
            }

            this.setItemSlot(EquipmentSlot.MAINHAND, tool);
            this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
            return true;
         }
      }

      return false;
   }

   public void autoEquipForWorkOrDefense() {
      if (!this.level().isClientSide() && !this.isSleeping()) {
         if (!this.getMainHandItem().isEmpty() && !this.isEquipmentAllowedByTribeTier(this.getMainHandItem())) {
            this.unequipHands();
         }

         if (this.isMagicUser()) {
            if (!this.getMainHandItem().isEmpty() || !this.getOffhandItem().isEmpty()) {
               this.unequipHands();
            }
         } else {
            AbstractTribalEntity.KoboldProfession prof = this.getProfession();
            if (prof == AbstractTribalEntity.KoboldProfession.GUARD) {
               if (!isWeapon(this.getMainHandItem()) || isRangedWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!isShield(this.getOffhandItem()) && this.hasShieldInInventory()) {
                  this.equipShieldFromInventory();
               }
            } else if (prof == AbstractTribalEntity.KoboldProfession.VIGILANT) {
               if (!isRangedWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!this.getOffhandItem().isEmpty() && isShield(this.getOffhandItem())) {
                  this.unequipShield();
               }
            } else if (prof == AbstractTribalEntity.KoboldProfession.HUNTER) {
               if (!isWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!this.getOffhandItem().isEmpty() && isShield(this.getOffhandItem())) {
                  this.unequipShield();
               }
            } else if (prof == AbstractTribalEntity.KoboldProfession.FARMER) {
               if (this.hasHoeInInventory()) {
                  if (!isHoe(this.getMainHandItem())) {
                     this.equipHoeForHarvesting();
                  }
               } else if (!isWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!this.getOffhandItem().isEmpty()) {
                  this.unequipShield();
               }
            } else {
               if (!this.equipBestWorkTool() && !isWeapon(this.getMainHandItem())) {
                  this.equipBestWeapon();
               }

               if (!isRangedWeapon(this.getMainHandItem()) && !isShield(this.getOffhandItem()) && this.hasShieldInInventory()) {
                  this.equipShieldFromInventory();
               }
            }
         }
      }
   }

   public void autoEquipWeaponsAndShield() {
      this.autoEquipForWorkOrDefense();
   }

   public void collectNearbyHuntDrops(ServerLevel level, Vec3 pos) {
      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER) {
         for (ItemEntity drop : level.getEntitiesOfClass(
            ItemEntity.class,
            new AABB(pos.x - 3.5, pos.y - 2.0, pos.z - 3.5, pos.x + 3.5, pos.y + 2.0, pos.z + 3.5),
            item -> item.isAlive() && (isRawMeat(item.getItem()) || isAnimalProduct(item.getItem()) || isCookedMeat(item.getItem()))
         )) {
            this.pickUpItem(level, drop);
         }
      }
   }

   public void collectNearbyEnemyDrops(ServerLevel level, Vec3 pos) {
      if (this.isDefender()) {
         for (ItemEntity drop : level.getEntitiesOfClass(
            ItemEntity.class,
            new AABB(pos.x - 4.5, pos.y - 2.5, pos.z - 4.5, pos.x + 4.5, pos.y + 2.5, pos.z + 4.5),
            item -> item.isAlive() && !item.hasPickUpDelay() && this.wantsToPickUpItem(item.getItem())
         )) {
            this.pickUpItem(level, drop);
         }
      }
   }

   public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource damageSource) {
      boolean result = super.killedEntity(level, victim, damageSource);
      this.onSlainTargetDrops(level, victim);
      return result;
   }

   public void onSlainTargetDrops(ServerLevel serverLevel, LivingEntity target) {
      if (target != null) {
         if (this.lastSlainTargetUUID != null && this.lastSlainTargetUUID.equals(target.getUUID()) && this.tickCount == this.lastSlainTargetTick) {
            return;
         }

         this.lastSlainTargetUUID = target.getUUID();
         this.lastSlainTargetTick = this.tickCount;
         if (!(target instanceof Animal animal && (this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER || this.isAnyQueen()))) {
            if (this.isDefender() && (target instanceof Enemy || target instanceof Monster)) {
               this.addTribeProsperity(3);
               if (this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD
                  || this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT
                  || this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS) {
                  int xpEarned = this.getMonsterKillXP(target);
                  if (this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS) {
                     xpEarned = Math.max(1, (int)(xpEarned * 1.25F));
                  }

                  this.addProfessionXP(xpEarned);
                  this.grantDefenderBonusDrops(serverLevel, target, this.getProfessionTier());
               }

               this.collectNearbyEnemyDrops(serverLevel, target.position());
            }
         } else {
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.HUNTER) {
               int xpEarned = this.getHuntingXPForAnimal(animal);
               this.addProfessionXP(xpEarned);
               this.addTribeProsperity(1);
               this.grantHunterBonusDrops(serverLevel, animal, this.getProfessionTier());
            }

            this.collectNearbyHuntDrops(serverLevel, target.position());
         }
      }
   }

   public int getHuntingXPForAnimal(LivingEntity animal) {
      if (animal instanceof Cow) {
         return 6;
      }

      if (!(animal instanceof Chicken) && !(animal instanceof Rabbit)) {
         String id = animal.getEncodeId();
         if (id != null) {
            if (id.contains("horse")
               || id.contains("hoglin")
               || id.contains("sniffer")
               || id.contains("polar_bear")
               || id.contains("camel")
               || id.contains("donkey")
               || id.contains("mule")) {
               return 6;
            }

            if (id.contains("frog") || id.contains("turtle") || id.contains("fox") || id.contains("cat") || id.contains("ocelot")) {
               return 3;
            }
         }

         return 4;
      } else {
         return 3;
      }
   }

   public void grantHunterBonusDrops(ServerLevel serverLevel, Animal animal, int tier) {
      if (tier >= 2) {
         ItemStack bonusMeat = ItemStack.EMPTY;
         ItemStack bonusProduct = ItemStack.EMPTY;
         if (animal instanceof Cow) {
            bonusMeat = new ItemStack(Items.BEEF, tier >= 4 ? 2 : 1);
            if (tier >= 3) {
               bonusProduct = new ItemStack(Items.LEATHER, tier >= 4 ? 2 : 1);
            }
         } else if (animal instanceof Pig) {
            bonusMeat = new ItemStack(Items.PORKCHOP, tier >= 4 ? 2 : 1);
            if (tier >= 3) {
               bonusProduct = new ItemStack(Items.BONE, tier >= 4 ? 2 : 1);
            }
         } else if (animal instanceof Chicken) {
            bonusMeat = new ItemStack(Items.CHICKEN, tier >= 4 ? 2 : 1);
            if (tier >= 3) {
               bonusProduct = new ItemStack(Items.FEATHER, tier >= 4 ? 2 : 1);
            }
         } else if (animal instanceof Sheep) {
            bonusMeat = new ItemStack(Items.MUTTON, tier >= 4 ? 2 : 1);
            if (tier >= 3) {
               bonusProduct = new ItemStack(((Block)Blocks.WOOL.white()).asItem(), tier >= 4 ? 2 : 1);
            }
         } else if (animal instanceof Rabbit) {
            bonusMeat = new ItemStack(Items.RABBIT, tier >= 4 ? 2 : 1);
            if (tier >= 3) {
               bonusProduct = new ItemStack(Items.RABBIT_HIDE, tier >= 4 ? 2 : 1);
            }
         } else {
            bonusMeat = new ItemStack(Items.BEEF, tier >= 4 ? 2 : 1);
         }

         if (!bonusMeat.isEmpty()) {
            ItemEntity meatEntity = new ItemEntity(serverLevel, animal.getX(), animal.getY(), animal.getZ(), bonusMeat);
            meatEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(meatEntity);
         }

         if (!bonusProduct.isEmpty()) {
            ItemEntity prodEntity = new ItemEntity(serverLevel, animal.getX(), animal.getY(), animal.getZ(), bonusProduct);
            prodEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(prodEntity);
         }

         if (tier >= 4 && this.random.nextFloat() < 0.2F) {
            ItemStack trophy = animal instanceof Rabbit ? new ItemStack(Items.RABBIT_FOOT) : new ItemStack(Items.LEATHER, 3);
            ItemEntity trophyEntity = new ItemEntity(serverLevel, animal.getX(), animal.getY(), animal.getZ(), trophy);
            trophyEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(trophyEntity);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, animal.getX(), animal.getY() + 0.5, animal.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
         }
      }
   }

   public int getMonsterKillXP(LivingEntity target) {
      if (target == null) {
         return 5;
      } else {
         String id = target.getEncodeId();
         if (id == null
            || !id.contains("warden")
               && !id.contains("wither")
               && !id.contains("dragon")
               && !id.contains("ravager")
               && !id.contains("evoker")
               && !id.contains("vindicator")
               && !id.contains("brute")
               && !id.contains("witch")
               && !id.contains("enderman")
               && !id.contains("elder_guardian")) {
            return target instanceof Enderman ? 15 : 6;
         } else {
            return 15;
         }
      }
   }

   public void grantDefenderBonusDrops(ServerLevel serverLevel, LivingEntity target, int tier) {
      if (tier >= 2 && target != null) {
         ItemStack drop = ItemStack.EMPTY;
         String id = target.getEncodeId();
         if (id != null) {
            if (id.contains("skeleton")) {
               drop = new ItemStack(Items.ARROW, tier >= 4 ? 3 : (tier == 3 ? 2 : 1));
            } else if (id.contains("zombie")) {
               drop = new ItemStack(Items.IRON_NUGGET, tier >= 4 ? 3 : (tier == 3 ? 2 : 1));
            } else if (id.contains("spider")) {
               drop = new ItemStack(Items.STRING, tier >= 4 ? 3 : (tier == 3 ? 2 : 1));
            } else if (id.contains("creeper")) {
               drop = new ItemStack(Items.GUNPOWDER, tier >= 4 ? 2 : 1);
            } else {
               drop = new ItemStack(Items.BONE, tier >= 4 ? 2 : 1);
            }
         } else {
            drop = new ItemStack(Items.IRON_NUGGET, 1);
         }

         if (!drop.isEmpty()) {
            ItemEntity itemEntity = new ItemEntity(serverLevel, target.getX(), target.getY() + 0.5, target.getZ(), drop);
            itemEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(itemEntity);
         }

         if (tier >= 3 && this.random.nextFloat() < (tier >= 4 ? 0.35F : 0.25F)) {
            ItemStack ingotDrop = new ItemStack(tier >= 4 && this.random.nextBoolean() ? Items.EMERALD : Items.IRON_INGOT);
            ItemEntity itemEntity = new ItemEntity(serverLevel, target.getX(), target.getY() + 0.5, target.getZ(), ingotDrop);
            itemEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(itemEntity);
         }

         if (this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS && tier >= 3 && this.random.nextFloat() < (tier >= 4 ? 0.4F : 0.25F)) {
            ItemStack arcaneDrop = new ItemStack(this.random.nextBoolean() ? Items.AMETHYST_SHARD : Items.GLOWSTONE_DUST, tier >= 4 ? 2 : 1);
            ItemEntity itemEntity = new ItemEntity(serverLevel, target.getX(), target.getY() + 0.5, target.getZ(), arcaneDrop);
            itemEntity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(itemEntity);
         }
      }
   }

   public boolean wantsToPickUpItem(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      if (!stack.is(Items.PUFFERFISH) && (!stack.is(Items.POISONOUS_POTATO) || this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER)) {
         if (this.isMagicUser() && isWeaponOrToolOrShield(stack)) {
            return false;
         }

         if (isEnemyLoot(stack)) {
            return this.isDefender();
         }

         if (this.isArmorUpgrade(stack)) {
            return true;
         }

         if (!isReadyToEatFood(stack) || !this.needsFood() && this.countReadyFoodInInventory() >= 4) {
            if (!this.isMagicUser()) {
               AbstractTribalEntity.KoboldProfession prof = this.getProfession();
               switch (prof) {
                  case FARMER:
                     if (isJunkItem(stack)) {
                        return false;
                     } else if (isHoe(stack)) {
                        if (this.hasHoeInInventory() && !(this.evaluateHoeRating(stack) > this.evaluateHoeRating(this.getMainHandItem()))) {
                           return false;
                        }

                        return true;
                     } else {
                        if (!isHarvestCropItem(stack) && !stack.is(Items.POISONOUS_POTATO)) {
                           if (isSeedItem(stack)) {
                              return true;
                           }

                           if (stack.is(Items.BONE_MEAL)) {
                              return true;
                           }

                           return false;
                        }

                        return true;
                     }
                  case GUARD:
                     if (isJunkItem(stack)) {
                        return false;
                     } else if (isWeapon(stack) && !isRangedWeapon(stack) && !isHoe(stack)) {
                        if (this.getMainHandItem().isEmpty()) {
                           return true;
                        } else {
                           if (this.evaluateWeaponRating(stack) > this.evaluateWeaponRating(this.getMainHandItem())) {
                              return true;
                           }

                           return false;
                        }
                     } else {
                        if (isShield(stack)) {
                           if (!isShield(this.getOffhandItem()) && !this.hasShieldInInventory()) {
                              return true;
                           }

                           return false;
                        }

                        return false;
                     }
                  case VIGILANT:
                     if (isJunkItem(stack)) {
                        return false;
                     } else if (isRangedWeapon(stack)) {
                        if (this.getMainHandItem().isEmpty()) {
                           return true;
                        } else {
                           if (this.evaluateWeaponRating(stack) > this.evaluateWeaponRating(this.getMainHandItem())) {
                              return true;
                           }

                           return false;
                        }
                     } else {
                        if (isArrowItem(stack)) {
                           if (this.getInventoryArrowCount() < 128) {
                              return true;
                           }

                           return false;
                        }

                        return false;
                     }
                  case HUNTER:
                     if (isJunkItem(stack)) {
                        return false;
                     } else if (!isRawMeat(stack) && !isCookedMeat(stack)) {
                        if (isAnimalProduct(stack)) {
                           return true;
                        } else if (!isAxe(stack) && !isRangedWeapon(stack)) {
                           if (isArrowItem(stack)) {
                              if (this.getInventoryArrowCount() < 64) {
                                 return true;
                              }

                              return false;
                           }

                           return false;
                        } else if (this.getMainHandItem().isEmpty()) {
                           return true;
                        } else {
                           if (this.evaluateWeaponRating(stack) > this.evaluateWeaponRating(this.getMainHandItem())) {
                              return true;
                           }

                           return false;
                        }
                     } else {
                        if (this.countRawMeatInInventory() < 32) {
                           return true;
                        }

                        return false;
                     }
                  case BUILDER:
                     if (!isPickaxe(stack) && !isAxe(stack) && !isShovel(stack)) {
                        if (!stack.is(ItemTags.PLANKS)
                           && !stack.is(ItemTags.LOGS)
                           && !stack.is(Items.COBBLESTONE)
                           && !stack.is(ItemTags.STONE_CRAFTING_MATERIALS)
                           && !stack.is(ItemTags.DIRT)
                           && !stack.is(Items.DIRT)
                           && !stack.is(Items.TORCH)) {
                           return false;
                        }

                        return true;
                     }

                     return true;
                  case CARPENTER:
                     if (isAxe(stack)) {
                        if (this.getMainHandItem().isEmpty()) {
                           return true;
                        } else {
                           if (this.evaluateWeaponRating(stack) > this.evaluateWeaponRating(this.getMainHandItem())) {
                              return true;
                           }

                           return false;
                        }
                     } else {
                        if (!stack.is(ItemTags.LOGS) && !stack.is(ItemTags.PLANKS) && !stack.is(ItemTags.SAPLINGS) && !stack.is(Items.STICK)) {
                           return false;
                        }

                        return true;
                     }
                  case ALCHEMIST:
                     if (!stack.is(Items.GLASS_BOTTLE)
                        && !stack.is(Items.POTION)
                        && !stack.is(Items.SPLASH_POTION)
                        && !stack.is(Items.BREWING_STAND)
                        && !stack.is(Items.NETHER_WART)
                        && !stack.is(Items.BLAZE_POWDER)
                        && !stack.is(Items.REDSTONE)
                        && !stack.is(Items.GLOWSTONE_DUST)
                        && !stack.is(Items.FERMENTED_SPIDER_EYE)
                        && !stack.is(Items.GOLDEN_CARROT)
                        && !stack.is(Items.GLISTERING_MELON_SLICE)
                        && !stack.is(Items.MAGMA_CREAM)
                        && !stack.is(Items.RABBIT_FOOT)
                        && !stack.is(Items.SUGAR)
                        && !stack.is(Items.BROWN_MUSHROOM)
                        && !stack.is(Items.RED_MUSHROOM)) {
                        Item var4;
                        if ((var4 = stack.getItem()) instanceof BlockItem) {
                           BlockItem bi = (BlockItem)var4;
                           if (bi.getBlock().defaultBlockState().is(BlockTags.FLOWERS)) {
                              return true;
                           }
                        }

                        return false;
                     }

                     return true;
                  case SCOUT:
                     if (!isWeapon(stack) && !isRangedWeapon(stack)) {
                        if (!stack.is(Items.COMPASS) && !stack.is(Items.SPYGLASS) && !stack.is(Items.FEATHER) && !stack.is(Items.LEATHER)) {
                           return false;
                        }

                        return true;
                     } else if (this.getMainHandItem().isEmpty()) {
                        return true;
                     } else {
                        if (this.evaluateWeaponRating(stack) > this.evaluateWeaponRating(this.getMainHandItem())) {
                           return true;
                        }

                        return false;
                     }
                  case MINER:
                     if (!isPickaxe(stack) && !isShovel(stack)) {
                        if (!isMineralOrResource(stack)
                           && !stack.is(ItemTags.COALS)
                           && !stack.is(Items.RAW_IRON)
                           && !stack.is(Items.RAW_COPPER)
                           && !stack.is(Items.RAW_GOLD)
                           && !stack.is(Items.COAL)
                           && !stack.is(Items.FLINT)) {
                           if (!stack.is(ItemTags.STONE_CRAFTING_MATERIALS)
                              && !stack.is(ItemTags.STONE_TOOL_MATERIALS)
                              && !stack.is(Items.COBBLESTONE)
                              && !stack.is(Items.COBBLED_DEEPSLATE)
                              && !stack.is(Items.STONE)
                              && !stack.is(Items.DEEPSLATE)
                              && !stack.is(Items.TUFF)
                              && !stack.is(Items.ANDESITE)
                              && !stack.is(Items.DIORITE)
                              && !stack.is(Items.GRANITE)) {
                              if (!stack.is(ItemTags.DIRT)
                                 && !stack.is(Items.DIRT)
                                 && !stack.is(Items.SAND)
                                 && !stack.is(Items.GRAVEL)
                                 && !stack.is(Items.CLAY_BALL)) {
                                 return false;
                              }

                              return true;
                           }

                           return true;
                        }

                        return true;
                     }

                     return true;
                  default:
                     if (this.isMagicUser()) {
                        return false;
                     } else if (isJunkItem(stack)) {
                        return false;
                     } else if (isWeapon(stack) && !isHoe(stack) && this.getMainHandItem().isEmpty()) {
                        return true;
                     } else {
                        return isShield(stack) && !isShield(this.getOffhandItem()) && !this.hasShieldInInventory() ? true : isMineralOrResource(stack);
                     }
               }
            } else if (isMineralOrResource(stack)) {
               return true;
            } else if (stack.is(Items.GLASS_BOTTLE)
               || stack.is(Items.POTION)
               || stack.is(Items.SPLASH_POTION)
               || stack.is(Items.NETHER_WART)
               || stack.is(Items.BLAZE_POWDER)
               || stack.is(Items.GLOWSTONE_DUST)
               || stack.is(Items.REDSTONE)
               || stack.is(Items.AMETHYST_SHARD)) {
               return true;
            } else if (!isHarvestCropItem(stack) && !isSeedItem(stack)) {
               return !isRawMeat(stack) && !isCookedMeat(stack) ? false : this.countRawMeatInInventory() < 16;
            } else {
               return true;
            }
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
      return this.wantsToPickUpItem(stack) && this.inventory.canAddItem(stack);
   }

   public void pickUpItem(ServerLevel level, ItemEntity itemEntity) {
      ItemStack stack = itemEntity.getItem();
      if (this.wantsToPickUpItem(stack) && this.inventory.canAddItem(stack)) {
         ItemStack remaining = this.inventory.addItem(stack);
         this.playSound(SoundEvents.ITEM_PICKUP, 0.25F, 1.2F);
         this.take(itemEntity, stack.getCount() - remaining.getCount());
         if (remaining.isEmpty()) {
            itemEntity.discard();
         } else {
            itemEntity.setItem(remaining);
         }

         if (this.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
            this.tryCraftBread();
         }

         if (this.needsFood()) {
            this.tryEatFromInventory();
         }

         this.autoEquipArmor();
         this.autoEquipWeaponsAndShield();
      }
   }

   protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
      super.dropCustomDeathLoot(level, damageSource, recentlyHit);

      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (!stack.isEmpty()) {
            this.spawnAtLocation(level, stack);
            this.inventory.setItem(i, ItemStack.EMPTY);
         }
      }

      EquipmentSlot[] var7;
      int var6 = (var7 = EquipmentSlot.values()).length;

      for (int var10 = 0; var10 < var6; var10++) {
         EquipmentSlot slot = var7[var10];
         ItemStack equipped = this.getItemBySlot(slot);
         if (!equipped.isEmpty()) {
            this.spawnAtLocation(level, equipped);
            this.setItemSlot(slot, ItemStack.EMPTY);
         }
      }
   }

   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (this.isDownedQueen()) {
         if (isHoldingBaculo(player)) {
            if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
               if (this.isMarkedForExecution()) {
                  serverPlayer.sendSystemMessage(
                     Component.translatable("message.newcolleaguemod.queen.already_sentenced", this.getQueenRankComponent()).withStyle(ChatFormatting.RED)
                  );
               } else {
                  PacketDistributor.sendToPlayer(
                     serverPlayer,
                     new OpenQueenDialoguePayload(this.getId(), this.getQueenTitle(), this.getTribeName(), false, false, true, true),
                     new CustomPacketPayload[0]
                  );
               }
            }

            return InteractionResult.SUCCESS;
         } else {
            if (!this.level().isClientSide()) {
               player.sendSystemMessage(
                  Component.translatable("message.newcolleaguemod.queen.downed_no_staff", this.getQueenRankComponent())
                     .withStyle(ChatFormatting.YELLOW)
               );
            }

            return InteractionResult.SUCCESS;
         }
      } else if (this.isSleeping()) {
         if (!this.level().isClientSide()) {
            this.stopSleeping();
            this.sleepCooldown = 100;
            if (this.doesAssignedArmorStandHaveArmor()) {
               this.needsArmorRetrieval = true;
            }
         }

         return InteractionResult.SUCCESS;
      } else if (this.isPurging()) {
         if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            MutableComponent kNameComp = this.getCustomGivenName().isEmpty()
               ? this.getProfession().getDisplayNameComponent()
               : Component.literal(this.getCustomGivenName());
            serverPlayer.sendSystemMessage(
               Component.literal("<").append(kNameComp).append("> ")
                  .withStyle(ChatFormatting.RED)
                  .append(
                     Component.translatable("message.newcolleaguemod.purging.suspended")
                        .withStyle(new ChatFormatting[]{ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC})
                  )
            );
            Level var45;
            if ((var45 = this.level()) instanceof ServerLevel) {
               ServerLevel sl = (ServerLevel)var45;
               sl.sendParticles(new DustParticleOptions(14229046, 1.2F), this.getX(), this.getY() + 1.1, this.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
               sl.sendParticles(ParticleTypes.CRIMSON_SPORE, this.getX(), this.getY() + 1.1, this.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
            }
         }

         return InteractionResult.SUCCESS;
      } else if (this.isAnyQueen() && isHoldingBaculo(player)) {
         if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (!this.understandsLanguage(serverPlayer)) {
               this.interactWithBaculo(serverPlayer);
            } else {
               PacketDistributor.sendToPlayer(
                  serverPlayer,
                  new OpenQueenDialoguePayload(
                     this.getId(),
                     this.getQueenTitle(),
                     this.getTribeName(),
                     this.isPacifistRouteChosen(),
                     this.isOwnedBy(serverPlayer),
                     KoboldGirlEntity.doesPlayerOwnAnyTribe(serverPlayer),
                     false,
                     this.collectPresentProfessionsSummary(serverPlayer)
                  ),
                  new CustomPacketPayload[0]
               );
            }
         }

         return InteractionResult.SUCCESS;
      } else {
         if (this.isInPlayerDuel() || this.isInQueenDuel()) {
            return InteractionResult.FAIL;
         }

         if (!this.isRebel()) {
            boolean understands = this.understandsLanguage(player);
            boolean isAlly = this.isOwnedBy(player);
            if (understands && isAlly) {
               ItemStack itemInHand = player.getItemInHand(hand);
               if (!player.isShiftKeyDown() && this.hasPendingExpeditionReward()) {
                  if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                     this.deliverPendingExpeditionRewards(serverPlayer);
                  }
                  return InteractionResult.SUCCESS;
               }
               if (player.isShiftKeyDown()) {
                  if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                     serverPlayer.openMenu(
                        new SimpleMenuProvider(
                           (id, playerInv, p) -> new KoboldGirlMenu(id, playerInv, this),
                           Component.translatable("entity.newcolleaguemod.kobold_girl.inventory")
                        ),
                        buf -> buf.writeInt(this.getId())
                     );
                  }

                  return InteractionResult.SUCCESS;
               } else if (itemInHand.is(Items.NAME_TAG) && itemInHand.has(DataComponents.CUSTOM_NAME)) {
                  if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                     Component customNameComp = (Component)itemInHand.get(DataComponents.CUSTOM_NAME);
                     if (customNameComp != null) {
                        String rawName = customNameComp.getString();
                        this.setCustomGivenName(rawName);
                        if (!player.getAbilities().instabuild) {
                           itemInHand.shrink(1);
                        }

                        this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.2F);
                        Level var129;
                        if ((var129 = this.level()) instanceof ServerLevel) {
                           ServerLevel sl = (ServerLevel)var129;
                           sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                        }

                        this.triggerActionAnimation();
                        serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.named", rawName));
                     }
                  }

                  return InteractionResult.SUCCESS;
               } else {
                  if (itemInHand.is(Items.EMERALD)
                     || itemInHand.is(Items.DIAMOND)
                     || itemInHand.is(Items.AMETHYST_SHARD) && (this.isAnyQueen() || this.getProfession() == AbstractTribalEntity.KoboldProfession.SORCERESS)) {
                     if (this.isAnyQueen()) {
                        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                           int boost = itemInHand.is(Items.DIAMOND) ? 50 : (itemInHand.is(Items.AMETHYST_SHARD) ? 10 : 15);
                           this.addProsperity(boost);
                           if (!player.getAbilities().instabuild) {
                              itemInHand.shrink(1);
                           }

                           this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.2F);
                           Level var109;
                           if ((var109 = this.level()) instanceof ServerLevel) {
                              ServerLevel sl = (ServerLevel)var109;
                              sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 16, 0.4, 0.5, 0.4, 0.1);
                              if (itemInHand.is(Items.AMETHYST_SHARD)) {
                                 sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.4, 0.4, 0.4, 0.1);
                              }
                           }

                           this.triggerActionAnimation();
                           Component speaker = this.getQueenSpeakerComponent();
                           Component ofrendaDesc = Component.translatable(
                              itemInHand.is(Items.AMETHYST_SHARD)
                                 ? "message.newcolleaguemod.offering.arcane"
                                 : "message.newcolleaguemod.offering.generous"
                           );
                           serverPlayer.sendSystemMessage(
                              speaker.copy()
                                 .append(
                                    Component.translatable(
                                       "message.newcolleaguemod.queen.offering_thanks",
                                       ofrendaDesc,
                                       boost,
                                       this.getProsperity(),
                                       this.getVillageTier().getDisplayNameComponent()
                                    )
                                 )
                           );
                        }

                        return InteractionResult.SUCCESS;
                     }

                     if (this.getProfession() != AbstractTribalEntity.KoboldProfession.NONE) {
                        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                           if (this.getProfessionTier() < 4) {
                              int xpGain = itemInHand.is(Items.DIAMOND) ? 250 : (itemInHand.is(Items.AMETHYST_SHARD) ? 50 : 75);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.2F);
                              Level var87;
                              if ((var87 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var87;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.0, this.getZ(), 16, 0.4, 0.5, 0.4, 0.1);
                                 if (itemInHand.is(Items.AMETHYST_SHARD)) {
                                    sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2, this.getZ(), 14, 0.4, 0.5, 0.4, 0.1);
                                 }
                              }

                              this.triggerActionAnimation();
                              this.addProfessionXP(xpGain);
                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? this.getProfession().getDisplayNameComponent()
                                 : Component.literal(this.getCustomGivenName());
                              Component motivo = Component.translatable(
                                 itemInHand.is(Items.AMETHYST_SHARD)
                                    ? "message.newcolleaguemod.training.amethyst"
                                    : "message.newcolleaguemod.training.gems"
                              );
                              serverPlayer.sendSystemMessage(
                                 Component.translatable(
                                    "message.newcolleaguemod.profession.trained",
                                    nameComp,
                                    motivo,
                                    xpGain,
                                    this.getProfessionXP()
                                 )
                              );
                           } else {
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.profession.max_tier"));
                           }
                        }

                        return InteractionResult.SUCCESS;
                     }
                  }

                  if (itemInHand.is(Items.GUNPOWDER)) {
                     if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                        boolean current = this.canEngageCreeper();
                        boolean next = !current;
                        this.setDesignatedAttackCreepers(next);
                        MutableComponent nameComp = this.isAnyQueen()
                           ? this.getQueenTitleComponent()
                           : (this.getCustomGivenName().isEmpty() ? this.getProfession().getDisplayNameComponent() : Component.literal(this.getCustomGivenName()));

                        if (next) {
                           serverPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.directive.creeper.attack", nameComp), true
                           );
                           this.playSound(SoundEvents.FIRECHARGE_USE, 1.0F, 1.2F);
                        } else {
                           serverPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.directive.creeper.ignore", nameComp), true
                           );
                           this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.2F);
                        }

                        Level var133;
                        if ((var133 = this.level()) instanceof ServerLevel) {
                           ServerLevel sl = (ServerLevel)var133;
                           sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
                        }
                     }

                     return InteractionResult.SUCCESS;
                  } else if (itemInHand.is(Items.ENDER_PEARL)) {
                     if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                        boolean current = this.canEngageEnderman();
                        boolean next = !current;
                        this.setDesignatedAttackEndermans(next);
                        MutableComponent nameComp = this.isAnyQueen()
                           ? this.getQueenTitleComponent()
                           : (this.getCustomGivenName().isEmpty() ? this.getProfession().getDisplayNameComponent() : Component.literal(this.getCustomGivenName()));

                        if (next) {
                           serverPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.directive.enderman.attack", nameComp), true
                           );
                           this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.2F);
                        } else {
                           serverPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.directive.enderman.ignore", nameComp), true
                           );
                           this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.2F);
                        }

                        Level var132;
                        if ((var132 = this.level()) instanceof ServerLevel) {
                           ServerLevel sl = (ServerLevel)var132;
                           sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
                        }
                     }

                     return InteractionResult.SUCCESS;
                  } else if (this.isMagicUser() && isWeaponOrToolOrShield(itemInHand)) {
                     if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                        MutableComponent titleComp = this.isAnyQueen()
                           ? this.getQueenTitleComponent()
                           : (this.getCustomGivenName().isEmpty()
                              ? AbstractTribalEntity.KoboldProfession.SORCERESS.getDisplayNameComponent()
                              : Component.literal(this.getCustomGivenName()));
                        serverPlayer.sendSystemMessage(
                           Component.translatable("message.newcolleaguemod.magic_user.no_weapons", titleComp)
                        );
                        this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.2F);
                     }

                     return InteractionResult.SUCCESS;
                  } else if (!this.isMagicUser()
                     && (isWeaponOrToolOrShield(itemInHand) || isAnyArmor(itemInHand))
                     && !this.isEquipmentAllowedByTribeTier(itemInHand)) {
                     if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                        MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                           ? (this.isAnyQueen() ? this.getQueenTitleComponent() : this.getProfession().getDisplayNameComponent())
                           : Component.literal(this.getCustomGivenName());
                        VillageTier tier = this.getVillageTier();
                        serverPlayer.sendSystemMessage(
                           Component.translatable(
                              "message.newcolleaguemod.equipment.tier_locked",
                              nameComp,
                              tier.getIcon(),
                              tier.getDisplayNameComponent()
                           )
                        );
                        this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.2F);
                     }

                     return InteractionResult.SUCCESS;
                  } else {
                     if (!this.isMagicUser()) {
                        if (isHoe(itemInHand)) {
                           if (this.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER) {
                              if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                                 this.setProfession(AbstractTribalEntity.KoboldProfession.FARMER);
                                 ItemStack toStore = itemInHand.copy();
                                 toStore.setCount(1);
                                 this.inventory.addItem(toStore);
                                 if (!player.getAbilities().instabuild) {
                                    itemInHand.shrink(1);
                                 }

                                 this.playSound(SoundEvents.VILLAGER_WORK_FARMER, 1.0F, 1.0F);
                                 Level var105;
                                 if ((var105 = this.level()) instanceof ServerLevel) {
                                    ServerLevel sl = (ServerLevel)var105;
                                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                                 }

                                 MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                    ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                    : Component.literal(this.getCustomGivenName());
                                 serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.farmer", nameComp));
                              }

                              return InteractionResult.SUCCESS;
                           }

                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              boolean newState = !this.canTillWildLand();
                              this.setCanTillWildLand(newState);
                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? AbstractTribalEntity.KoboldProfession.FARMER.getDisplayNameComponent()
                                 : Component.literal(this.getCustomGivenName());
                              if (newState) {
                                 serverPlayer.sendSystemMessage(
                                    Component.translatable("message.newcolleaguemod.farmer.till_enabled", nameComp),
                                    true
                                 );
                                 this.playSound(SoundEvents.HOE_TILL.value(), 1.0F, 1.0F);
                                 Level var124;
                                 if ((var124 = this.level()) instanceof ServerLevel) {
                                    ServerLevel sl = (ServerLevel)var124;
                                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                                 }
                              } else {
                                 serverPlayer.sendSystemMessage(
                                    Component.translatable("message.newcolleaguemod.farmer.till_disabled", nameComp),
                                    true
                                 );
                                 this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
                              }
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (isRangedWeapon(itemInHand) && this.getProfession() != AbstractTribalEntity.KoboldProfession.HUNTER) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.HUNTER);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                              Level var103;
                              if ((var103 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var103;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.hunter", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if ((itemInHand.is(ItemTags.SWORDS) || itemInHand.is(Items.MACE) || itemInHand.is(Items.TRIDENT) || isShield(itemInHand))
                           && this.getProfession() != AbstractTribalEntity.KoboldProfession.GUARD) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.GUARD);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                              Level var102;
                              if ((var102 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var102;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.guard", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if ((itemInHand.is(Items.TORCH) || itemInHand.is(Items.SPYGLASS))
                           && this.getProfession() != AbstractTribalEntity.KoboldProfession.VIGILANT) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.VIGILANT);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                              Level var101;
                              if ((var101 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var101;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.vigilant", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (itemInHand.is(ItemTags.SHOVELS) && this.getProfession() != AbstractTribalEntity.KoboldProfession.BUILDER) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.BUILDER);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.STONE_PLACE, 1.0F, 1.0F);
                              Level var100;
                              if ((var100 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var100;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.builder", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (itemInHand.is(ItemTags.PICKAXES) && this.getProfession() != AbstractTribalEntity.KoboldProfession.MINER) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.MINER);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.0F);
                              Level var99;
                              if ((var99 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var99;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.miner", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (itemInHand.is(ItemTags.PICKAXES) && this.getProfession() == AbstractTribalEntity.KoboldProfession.MINER) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              MinerMiningMode nextMode = this.getMiningMode().next();
                              this.setMiningMode(nextMode);
                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? AbstractTribalEntity.KoboldProfession.MINER.getDisplayNameComponent()
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(
                                 Component.translatable("message.newcolleaguemod.miner.mode_changed", nameComp, nextMode.getDisplayNameComponent()), true
                              );
                              serverPlayer.sendSystemMessage(Component.literal("§7↳ §f").append(nextMode.getDescriptionComponent()));
                              this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.3F);
                              Level var118;
                              if ((var118 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var118;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (this.getProfession() == AbstractTribalEntity.KoboldProfession.MINER && MinerTargetResource.fromItem(itemInHand) != null) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              MinerTargetResource target = MinerTargetResource.fromItem(itemInHand);
                              this.setMiningTarget(target);
                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? AbstractTribalEntity.KoboldProfession.MINER.getDisplayNameComponent()
                                 : Component.literal(this.getCustomGivenName());
                              int optimalY = target.getOptimalY(this.level(), this.blockPosition());
                              serverPlayer.sendSystemMessage(
                                 Component.translatable(
                                    "message.newcolleaguemod.miner.target_changed",
                                    nameComp,
                                    Component.literal(target.getColorCode()).append(target.getDisplayNameComponent()),
                                    optimalY
                                 ),
                                 true
                              );
                              this.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.2F);
                              Level var131;
                              if ((var131 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var131;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if (this.getProfession() == AbstractTribalEntity.KoboldProfession.MINER
                           && (itemInHand.is(Items.STICK) || itemInHand.is(Items.TORCH) || itemInHand.is(Items.COMPASS))
                           && player.isShiftKeyDown()) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setMiningTarget(MinerTargetResource.ALL);
                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? AbstractTribalEntity.KoboldProfession.MINER.getDisplayNameComponent()
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(
                                 Component.translatable("message.newcolleaguemod.miner.target_reset", nameComp), true
                              );
                              this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.2F);
                              Level var96;
                              if ((var96 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var96;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if ((
                              itemInHand.is(Items.BREWING_STAND)
                                 || itemInHand.is(Items.GLASS_BOTTLE)
                                 || itemInHand.is(Items.GOLDEN_CARROT)
                                 || itemInHand.is(Items.GLISTERING_MELON_SLICE)
                           )
                           && this.getProfession() != AbstractTribalEntity.KoboldProfession.ALCHEMIST) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.ALCHEMIST);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.BREWING_STAND_BREW, 1.0F, 1.0F);
                              Level var95;
                              if ((var95 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var95;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.alchemist", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if ((
                              itemInHand.is(Items.COMPASS)
                                 || itemInHand.is(Items.RECOVERY_COMPASS)
                                 || itemInHand.is(Items.MAP)
                                 || itemInHand.is(Items.FILLED_MAP)
                           )
                           && this.getProfession() != AbstractTribalEntity.KoboldProfession.SCOUT) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.SCOUT);
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
                              Level var94;
                              if ((var94 = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)var94;
                                 sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(
                                 Component.translatable("message.newcolleaguemod.assign.scout", nameComp, this.getTribeQueenRankComponent())
                              );
                           }

                           return InteractionResult.SUCCESS;
                        }

                        if ((itemInHand.is(Items.AMETHYST_SHARD) || itemInHand.is(Items.BLAZE_ROD) || itemInHand.is(Items.ENCHANTED_BOOK))
                           && this.getProfession() != AbstractTribalEntity.KoboldProfession.SORCERESS) {
                           if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                              this.setProfession(AbstractTribalEntity.KoboldProfession.SORCERESS);
                              this.setProfessionTier(1);
                              this.setProfessionXP(0);
                              this.unequipHands();
                              this.purgeWeaponsAndToolsForMagicUser();
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              this.inventory.addItem(toStore);
                              if (!player.getAbilities().instabuild) {
                                 itemInHand.shrink(1);
                              }

                              this.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.2F);
                              this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
                              Level varSor;
                              if ((varSor = this.level()) instanceof ServerLevel) {
                                 ServerLevel sl = (ServerLevel)varSor;
                                 sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.5, 0.4, 0.1);
                                 sl.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.2, this.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
                              }

                              MutableComponent nameComp = this.getCustomGivenName().isEmpty()
                                 ? Component.translatable("entity_name.newcolleaguemod.this_subject")
                                 : Component.literal(this.getCustomGivenName());
                              serverPlayer.sendSystemMessage(Component.translatable("message.newcolleaguemod.assign.sorceress", nameComp));
                           }

                           return InteractionResult.SUCCESS;
                        }
                     }

                     if (!itemInHand.isEmpty()) {
                        FoodProperties food = (FoodProperties)itemInHand.get(DataComponents.FOOD);
                        if (food == null) {
                           Equippable equippable = (Equippable)itemInHand.get(DataComponents.EQUIPPABLE);
                           if (equippable != null && equippable.slot().isArmor()) {
                              EquipmentSlot slot = equippable.slot();
                              if (!this.isEquipmentAllowedByTribeTier(itemInHand)) {
                                 if (!this.level().isClientSide() && player instanceof ServerPlayer sp) {
                                    Component speaker = this.getQueenSpeakerComponent();
                                    sp.sendSystemMessage(
                                       speaker.copy()
                                          .append(
                                             Component.translatable("message.newcolleaguemod.armor.tier_locked", this.getVillageTier().getDisplayNameComponent())
                                          )
                                    );
                                 }

                                 return InteractionResult.CONSUME;
                              } else {
                                 if (!this.level().isClientSide()) {
                                    ItemStack current = this.getItemBySlot(slot);
                                    ItemStack toEquip = itemInHand.copy();
                                    toEquip.setCount(1);
                                    this.setItemSlot(slot, toEquip);
                                    if (!player.getAbilities().instabuild) {
                                       itemInHand.shrink(1);
                                    }

                                    Level var12;
                                    if (!current.isEmpty() && !player.getInventory().add(current) && (var12 = this.level()) instanceof ServerLevel) {
                                       ServerLevel serverLevel = (ServerLevel)var12;
                                       this.spawnAtLocation(serverLevel, current);
                                    }

                                    if (equippable.equipSound() != null) {
                                       this.playSound((SoundEvent)equippable.equipSound().value(), 1.0F, 1.0F);
                                    }
                                 }

                                 return InteractionResult.SUCCESS;
                              }
                           } else if (!isWeapon(itemInHand) && !isHoe(itemInHand) && !isShield(itemInHand)) {
                              if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                                 this.speakToPlayer(serverPlayer);
                              }

                              return InteractionResult.SUCCESS;
                           } else {
                              if (!this.level().isClientSide()) {
                                 ItemStack toStore = itemInHand.copy();
                                 toStore.setCount(1);
                                 if (this.inventory.canAddItem(toStore)) {
                                    this.inventory.addItem(toStore);
                                    if (!player.getAbilities().instabuild) {
                                       itemInHand.shrink(1);
                                    }

                                    this.playSound((SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
                                    Level var112;
                                    if ((var112 = this.level()) instanceof ServerLevel) {
                                       ServerLevel serverLevel = (ServerLevel)var112;
                                       serverLevel.sendParticles(
                                          ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 4, 0.2, 0.2, 0.2, 0.05
                                       );
                                    }

                                    if (this.isThreatened()) {
                                       this.equipForCombat(true);
                                    } else if (this.isHunting()) {
                                       this.equipForCombat(false);
                                    }
                                 }
                              }

                              return InteractionResult.SUCCESS;
                           }
                        } else if (this.needsFood()) {
                           if (!this.isEating() && this.eatCooldown <= 0) {
                              if (!this.level().isClientSide()) {
                                 ItemStack toEat = itemInHand.copy();
                                 toEat.setCount(1);
                                 if (!player.getAbilities().instabuild) {
                                    itemInHand.shrink(1);
                                 }

                                 this.startEating(toEat, food);
                              }

                              return InteractionResult.SUCCESS;
                           } else {
                              return InteractionResult.CONSUME;
                           }
                        } else {
                           if (!this.level().isClientSide()) {
                              ItemStack toStore = itemInHand.copy();
                              toStore.setCount(1);
                              ItemStack remaining = this.inventory.addItem(toStore);
                              if (remaining.isEmpty()) {
                                 if (!player.getAbilities().instabuild) {
                                    itemInHand.shrink(1);
                                 }

                                 this.playSound(SoundEvents.ITEM_PICKUP, 0.3F, 1.2F);
                                 Level var111;
                                 if ((var111 = this.level()) instanceof ServerLevel) {
                                    ServerLevel serverLevel = (ServerLevel)var111;
                                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
                                 }
                              }
                           }

                           return InteractionResult.SUCCESS;
                        }
                     } else {
                        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                           AbstractTribalEntity.CommandStance current = this.getCommandStance();

                           AbstractTribalEntity.CommandStance next = switch (current) {
                              case WORK -> AbstractTribalEntity.CommandStance.FOLLOW;
                              case FOLLOW -> AbstractTribalEntity.CommandStance.GUARD;
                              case GUARD -> AbstractTribalEntity.CommandStance.WORK;
                           };
                           this.setCommandStance(next);
                           if (next == AbstractTribalEntity.CommandStance.GUARD) {
                              this.setGuardPosition(this.blockPosition());
                           }

                           MutableComponent nameComp = this.isAnyQueen()
                              ? this.getQueenTitleComponent()
                              : (this.getCustomGivenName().isEmpty() ? this.getProfession().getDisplayNameComponent() : Component.literal(this.getCustomGivenName()));
                           serverPlayer.sendSystemMessage(
                              Component.translatable("message.newcolleaguemod.stance.changed", nameComp, next.getIcon(), next.getDisplayNameComponent()), true
                           );
                           this.playSound(
                              next == AbstractTribalEntity.CommandStance.FOLLOW
                                 ? SoundEvents.BELL_BLOCK
                                 : (
                                    next == AbstractTribalEntity.CommandStance.GUARD
                                       ? (SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value()
                                       : ModSounds.KOBOLD_ACCEPT.get()
                                 ),
                              1.0F,
                              1.2F
                           );
                           Level serverLevel;
                           if ((serverLevel = this.level()) instanceof ServerLevel) {
                              ServerLevel sl = (ServerLevel)serverLevel;
                              sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
                           }
                        }

                        return InteractionResult.SUCCESS;
                     }
                  }
               }
            } else if (this.isAnyQueen() && this.isPacifistRouteChosen() && understands && !isHoldingBaculo(player)) {
               if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                  this.playSound(ModSounds.KOBOLD_TRADE.get(), this.getSoundVolume(), this.getVoicePitch());
                  this.updatePacifistOfferForPlayer(serverPlayer);
                  this.setTradingPlayer(serverPlayer);
                  this.openTradingScreen(serverPlayer, Component.translatable("gui.newcolleaguemod.development_title", this.getTribeName()), 1);
               }

               return InteractionResult.SUCCESS;
            } else {
               if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                  this.speakToPlayer(serverPlayer);
               }

               return InteractionResult.SUCCESS;
            }
         } else if (isHoldingBaculo(player)) {
            ItemStack staff = player.getMainHandItem().is((Item)ModItems.BACULO.get()) ? player.getMainHandItem() : player.getOffhandItem();
            if (BaculoItem.hasCorruptedEssence(staff)) {
               if (!this.level().isClientSide()) {
                  BaculoEventHandler.sendFloatingMessage(player, Component.translatable("message.newcolleaguemod.baculo.already_has_essence").withStyle(ChatFormatting.RED));
               }

               return InteractionResult.SUCCESS;
            } else if (BaculoItem.hasQueenSoul(staff)) {
               if (!this.level().isClientSide()) {
                  String soulRank = BaculoItem.getQueenSoulRank(staff);
                  BaculoEventHandler.sendFloatingMessage(player, Component.translatable("message.newcolleaguemod.baculo.already_has_queen_soul", Component.translatable(BaculoItem.getQueenRankTranslationKey(soulRank))).withStyle(ChatFormatting.RED));
               }

               return InteractionResult.SUCCESS;
            } else {
               if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                  BaculoEventHandler.extractCorruptedEssence(serverPlayer, staff, this);
               }

               return InteractionResult.SUCCESS;
            }
         } else {
            if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
               this.speakRebelToPlayer(serverPlayer);
            }

            return InteractionResult.SUCCESS;
         }
      }
   }

   public enum FollowScope {
      ALL,
      HALF,
      PROFESSION
   }

   public List<String> collectPresentProfessionsSummary(ServerPlayer player) {
      List<String> result = new ArrayList<>();
      Level level = this.level();
      if (level instanceof ServerLevel serverLevel) {
         List<AbstractTribalEntity> tribe = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         );
         Map<AbstractTribalEntity.KoboldProfession, Integer> counts = new LinkedHashMap<>();
         for (AbstractTribalEntity m : tribe) {
            if (!m.isAnyQueen()) {
               counts.merge(m.getProfession(), 1, Integer::sum);
            }
         }
         for (Map.Entry<AbstractTribalEntity.KoboldProfession, Integer> entry : counts.entrySet()) {
            result.add(entry.getKey().name() + ":" + entry.getValue());
         }
      }
      return result;
   }

   public void handleDialogueAction(ServerPlayer player, int actionId) {
      this.handleDialogueAction(player, actionId, "");
   }

   public void handleDialogueAction(ServerPlayer player, int actionId, String extraData) {
      if (player != null && this.isAlive() && !(this.distanceToSqr(player) > 64.0)) {
         switch (actionId) {
            case 1: {
               this.getLookControl().setLookAt(player, 30.0F, 30.0F);
               this.setYBodyRot(this.getYHeadRot());
               Component speaker = this.getQueenSpeakerComponent();
               Component msg = Component.translatable("message.newcolleaguemod.dialogue.just_passing").withStyle(ChatFormatting.AQUA);
               player.sendSystemMessage(speaker.copy().append(msg));
               this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 0.9F, 1.1F);
               Level var13;
               if ((var13 = this.level()) instanceof ServerLevel) {
                  ServerLevel serverLevel = (ServerLevel)var13;
                  serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
               }
               break;
            }
            case 2: {
               if (this.pacifistRouteChosen) {
                  Component speaker = this.getQueenSpeakerComponent();
                  Component msg = Component.translatable("message.newcolleaguemod.dialogue.pacifist_locked")
                     .withStyle(ChatFormatting.RED);
                  player.sendSystemMessage(speaker.copy().append(msg));
                  return;
               }

               this.startPlayerDominanceDuel(player);
               break;
            }
            case 3: {
               this.getLookControl().setLookAt(player, 30.0F, 30.0F);
               this.setYBodyRot(this.getYHeadRot());
               boolean wasChosen = this.pacifistRouteChosen;
               this.pacifistRouteChosen = true;
               Component speaker = this.getQueenSpeakerComponent();
               if (!wasChosen) {
                  Component msg = Component.translatable(
                     doesPlayerOwnAnyTribe(player)
                        ? "message.newcolleaguemod.dialogue.pacifist_start_ruler"
                        : "message.newcolleaguemod.dialogue.pacifist_start"
                  ).withStyle(ChatFormatting.GREEN);
                  player.sendSystemMessage(speaker.copy().append(msg));
               }

               this.playSound(ModSounds.KOBOLD_TRADE.get(), 0.9F, 1.0F);
               Level var6;
               if ((var6 = this.level()) instanceof ServerLevel) {
                  ServerLevel serverLevel = (ServerLevel)var6;
                  serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
               }

               this.updatePacifistOfferForPlayer(player);
               this.setTradingPlayer(player);
               this.openTradingScreen(player, Component.translatable("gui.newcolleaguemod.development_title", this.getTribeName()), 1);
               break;
            }
            case 4:
               this.broadcastFollowCommand(player, FollowScope.ALL, null);
               break;
            case 15:
               this.broadcastFollowCommand(player, FollowScope.HALF, null);
               break;
            case 16: {
               AbstractTribalEntity.KoboldProfession targetProf = AbstractTribalEntity.KoboldProfession.fromString(extraData);
               this.broadcastFollowCommand(player, FollowScope.PROFESSION, targetProf);
               break;
            }
            case 5:
               this.broadcastCommandStance(player, AbstractTribalEntity.CommandStance.WORK);
               break;
            case 6:
               this.broadcastCommandStance(player, AbstractTribalEntity.CommandStance.GUARD);
               break;
            case 7:
               this.collectTributesForRuler(player);
               break;
            case 8:
               this.sendTribeReportToRuler(player);
               break;
            case 9:
               this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
               this.openTribalBuildingScreen(player);
               break;
            case 10:
               if (this.isDownedQueen()) {
                  this.executeJudgment(player, false);
               }
               break;
            case 11:
               if (this.isDownedQueen()) {
                  this.executeJudgment(player, true);
               }
               break;
            case 12:
               this.toggleTribeAttackCreepers(player);
               break;
            case 13:
               this.toggleTribeAttackEndermans(player);
               break;
            case 14:
               this.proclaimVillageTierAscension(player);
         }
      }
   }

   public void broadcastCommandStance(ServerPlayer player, AbstractTribalEntity.CommandStance stance) {
      Level var4;
      if (player != null && (var4 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var4;
         List<AbstractTribalEntity> tribe = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         );
         Set<AbstractTribalEntity> targets = new HashSet<>(tribe);
         targets.add(this);
         int count = 0;

         for (AbstractTribalEntity girl : targets) {
            girl.setCommandStance(stance);
            if (stance == AbstractTribalEntity.CommandStance.GUARD) {
               girl.setGuardPosition(girl.blockPosition());
            }

            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, girl.getX(), girl.getY() + 1.2, girl.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
            count++;
         }
         String orderKey = switch (stance) {
            case WORK -> "message.newcolleaguemod.stance_order.work";
            case FOLLOW -> "message.newcolleaguemod.stance_order.follow";
            case GUARD -> "message.newcolleaguemod.stance_order.guard";
         };
         Component speaker = this.getQueenSpeakerComponent();
         player.sendSystemMessage(
            speaker.copy().append(Component.translatable("message.newcolleaguemod.stance_order.broadcast", Component.translatable(orderKey), count, this.getQueenTitleComponent()).withStyle(ChatFormatting.YELLOW))
         );
         this.playSound(
            stance == AbstractTribalEntity.CommandStance.FOLLOW
               ? SoundEvents.BELL_BLOCK
               : (
                  stance == AbstractTribalEntity.CommandStance.GUARD
                     ? (SoundEvent)SoundEvents.ARMOR_EQUIP_GENERIC.value()
                     : ModSounds.KOBOLD_ACCEPT.get()
               ),
            1.0F,
            1.0F
         );
      }
   }

   public void broadcastFollowCommand(ServerPlayer player, FollowScope scope, @Nullable KoboldProfession targetProfession) {
      Level level = this.level();
      if (player != null && level instanceof ServerLevel serverLevel) {
         List<AbstractTribalEntity> tribe = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         );

         List<AbstractTribalEntity> followers = new ArrayList<>();
         List<AbstractTribalEntity> stayers = new ArrayList<>();

         switch (scope) {
            case ALL -> {
               followers.addAll(tribe);
               if (!followers.contains(this)) {
                  followers.add(this);
               }
            }
            case HALF -> {
               List<AbstractTribalEntity> subjects = new ArrayList<>();
               for (AbstractTribalEntity girl : tribe) {
                  if (!girl.isAnyQueen()) {
                     subjects.add(girl);
                  }
               }
               int halfCount = Math.max(1, (subjects.size() + 1) / 2);
               for (int i = 0; i < subjects.size(); i++) {
                  if (i < halfCount) {
                     followers.add(subjects.get(i));
                  } else {
                     stayers.add(subjects.get(i));
                  }
               }
               if (subjects.isEmpty()) {
                  followers.add(this);
               } else {
                  stayers.add(this);
               }
            }
            case PROFESSION -> {
               for (AbstractTribalEntity girl : tribe) {
                  if (!girl.isAnyQueen()) {
                     if (targetProfession != null && girl.getProfession() == targetProfession) {
                        followers.add(girl);
                     } else {
                        stayers.add(girl);
                     }
                  }
               }
               stayers.add(this);
            }
         }

         for (AbstractTribalEntity girl : followers) {
            girl.setCommandStance(AbstractTribalEntity.CommandStance.FOLLOW);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, girl.getX(), girl.getY() + 1.2, girl.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
         }

         for (AbstractTribalEntity girl : stayers) {
            if (girl.getCommandStance() == AbstractTribalEntity.CommandStance.FOLLOW) {
               girl.setCommandStance(AbstractTribalEntity.CommandStance.WORK);
            }
         }

         Component speaker = this.getQueenSpeakerComponent();
         Component orderMsg = switch (scope) {
            case ALL -> Component.translatable("message.newcolleaguemod.follow_order.all", followers.size(), this.getQueenTitleComponent());
            case HALF -> Component.translatable("message.newcolleaguemod.follow_order.half", followers.size());
            case PROFESSION -> {
               MutableComponent profPlural = targetProfession != null
                  ? targetProfession.getPluralDisplayNameComponent()
                  : Component.translatable("profession.newcolleaguemod.specialists");
               yield Component.translatable("message.newcolleaguemod.follow_order.profession", profPlural, followers.size());
            }
         };

         player.sendSystemMessage(speaker.copy().append(orderMsg.copy().withStyle(ChatFormatting.YELLOW)));
         this.playSound(SoundEvents.BELL_BLOCK, 1.0F, 1.0F);
      }
   }

   public void toggleTribeAttackCreepers(ServerPlayer player) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         boolean newState = !this.canEngageCreeper();
         this.setDesignatedAttackCreepers(newState);

         for (AbstractTribalEntity m : serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         )) {
            m.setDesignatedAttackCreepers(newState);
         }

         player.sendSystemMessage(Component.translatable(
            newState ? "message.newcolleaguemod.tribe_directive.creeper.attack" : "message.newcolleaguemod.tribe_directive.creeper.ignore",
            this.getTribeName()
         ));
         this.playSound(newState ? SoundEvents.FIRECHARGE_USE : ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
      }
   }

   public void toggleTribeAttackEndermans(ServerPlayer player) {
      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         boolean newState = !this.canEngageEnderman();
         this.setDesignatedAttackEndermans(newState);

         for (AbstractTribalEntity m : serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         )) {
            m.setDesignatedAttackEndermans(newState);
         }

         player.sendSystemMessage(Component.translatable(
            newState ? "message.newcolleaguemod.tribe_directive.enderman.attack" : "message.newcolleaguemod.tribe_directive.enderman.ignore",
            this.getTribeName()
         ));
         this.playSound(newState ? SoundEvents.ENDERMAN_TELEPORT : ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
      }
   }

   public void collectTributesForRuler(ServerPlayer player) {
      Level var3;
      if (player != null && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         int prosperity = this.getProsperity();
         if (prosperity < 100) {
            Component speaker = this.getQueenSpeakerComponent();
            Component msg = Component.translatable("message.newcolleaguemod.tribute.insufficient", prosperity)
               .withStyle(ChatFormatting.AQUA);
            player.sendSystemMessage(speaker.copy().append(msg));
            this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
            return;
         }

         long now = serverLevel.getGameTime();
         List<AbstractTribalEntity> tribe = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            k -> k.isAlive() && k.isOwnedBy(player) && Objects.equals(k.getTribeName(), this.getTribeName())
         );
         int farmers = 0;
         int hunters = 0;
         int guards = 0;
         int vigilants = 0;
         int tier2Count = 0;

         for (AbstractTribalEntity k : tribe) {
            if (!k.isAnyQueen()) {
               switch (k.getProfession()) {
                  case FARMER:
                     farmers++;
                     break;
                  case GUARD:
                     guards++;
                     break;
                  case VIGILANT:
                     vigilants++;
                     break;
                  case HUNTER:
                     hunters++;
               }

               if (k.getProfessionTier() >= 2) {
                  tier2Count++;
               }
            }
         }

         int tributeTier;
         String tributeTierKey;
         if (prosperity >= 1000) {
            tributeTier = 5;
            tributeTierKey = "tribute_tier.newcolleaguemod.5";
         } else if (prosperity >= 750) {
            tributeTier = 4;
            tributeTierKey = "tribute_tier.newcolleaguemod.4";
         } else if (prosperity >= 500) {
            tributeTier = 3;
            tributeTierKey = "tribute_tier.newcolleaguemod.3";
         } else if (prosperity >= 200) {
            tributeTier = 2;
            tributeTierKey = "tribute_tier.newcolleaguemod.2";
         } else {
            tributeTier = 1;
            tributeTierKey = "tribute_tier.newcolleaguemod.1";
         }

         int villageTierLevel = this.getVillageTier() != null ? this.getVillageTier().getLevel() : 1;

         float villageMult = switch (villageTierLevel) {
            case 2 -> 1.1F;
            case 3 -> 1.2F;
            case 4 -> 1.35F;
            default -> 1.0F;
         };
         float factor = Math.max(0.5F, prosperity / 200.0F);
         List<ItemStack> tributes = new ArrayList<>();
         int breadCount = Math.min(64, Math.max(4, Math.round((farmers * 3 + 4) * factor * villageMult)));
         tributes.add(new ItemStack(Items.BREAD, breadCount));
         int wheatCount = Math.min(64, Math.max(6, Math.round((farmers * 4 + 6) * factor * villageMult)));
         tributes.add(new ItemStack(Items.WHEAT, wheatCount));
         int meatCount = Math.min(64, Math.max(4, Math.round((hunters * 3 + 4) * factor * villageMult)));
         tributes.add(new ItemStack(Items.COOKED_BEEF, meatCount));
         if (tributeTier >= 2) {
            int leatherCount = Math.min(64, Math.max(4, Math.round((hunters * 2 + 4) * factor * villageMult)));
            tributes.add(new ItemStack(Items.LEATHER, leatherCount));
            int carrotCount = Math.min(64, Math.max(4, Math.round((farmers * 3 + 4) * factor * villageMult)));
            tributes.add(new ItemStack(Items.CARROT, carrotCount));
            int coalCount = Math.min(64, Math.max(8, Math.round(12.0F * factor * villageMult)));
            tributes.add(new ItemStack(Items.COAL, coalCount));
         }

         int defenders = guards + vigilants;
         int arrowCount = Math.min(64, Math.max(8, Math.round((defenders * 4 + 8) * factor * villageMult)));
         tributes.add(new ItemStack(Items.ARROW, arrowCount));
         int ironCount = Math.min(64, Math.max(2, Math.round((defenders * 2 + 4) * factor * villageMult)));
         tributes.add(new ItemStack(Items.IRON_INGOT, ironCount));

         int emeraldCount = switch (tributeTier) {
            case 2 -> Math.min(64, Math.round((2 + this.random.nextInt(3)) * villageMult));
            case 3 -> Math.min(64, Math.round((6 + this.random.nextInt(4)) * villageMult));
            case 4 -> Math.min(64, Math.round((10 + this.random.nextInt(6) + tier2Count) * villageMult));
            case 5 -> Math.min(64, Math.round((16 + this.random.nextInt(12) + tier2Count) * villageMult));
            default -> 1;
         };
         tributes.add(new ItemStack(Items.EMERALD, emeraldCount));
         if (tributeTier >= 3) {
            int goldCount = Math.min(64, Math.round((tributeTier >= 4 ? 10 + this.random.nextInt(8) : 4 + this.random.nextInt(4)) * villageMult));
            tributes.add(new ItemStack(Items.GOLD_INGOT, goldCount));
            tributes.add(new ItemStack(Items.GOLDEN_CARROT, Math.min(32, Math.max(4, Math.round(6.0F * villageMult)))));
            tributes.add(new ItemStack(Items.OAK_PLANKS, Math.min(64, Math.max(16, Math.round(20.0F * villageMult)))));
         }

         if (tributeTier >= 4) {
            tributes.add(new ItemStack(Items.AMETHYST_SHARD, Math.min(32, Math.max(8, Math.round(10.0F * villageMult)))));
            tributes.add(new ItemStack(Items.EXPERIENCE_BOTTLE, Math.min(32, Math.max(4, Math.round(6.0F * villageMult)))));
            tributes.add(new ItemStack(Items.GOLDEN_APPLE, 1));
         }

         if (tributeTier >= 5) {
            int diamondCount = Math.min(8, Math.max(1, Math.round((1 + this.random.nextInt(3)) * (villageTierLevel >= 4 ? 1.5F : 1.0F))));
            tributes.add(new ItemStack(Items.DIAMOND, diamondCount));
            tributes.add(new ItemStack(Items.GOLDEN_APPLE, 1 + this.random.nextInt(2)));
            tributes.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + this.random.nextInt(9)));
            tributes.add(new ItemStack(Items.COOKED_PORKCHOP, Math.min(64, Math.round(32.0F * villageMult))));
            ItemStack legendaryPotion = KoboldAlchemistGoal.createLegendaryElixir(null);
            tributes.add(legendaryPotion);
         }

         for (ItemStack stack : tributes) {
            if (!player.getInventory().add(stack)) {
               player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
         }

         int claimedProsperity = prosperity;
         this.setProsperity(0);
         this.lastTributeTime = now;
         Component speaker = this.getQueenSpeakerComponent();
         MutableComponent tributeTierComp = Component.translatable(tributeTierKey);
         if (tributeTier >= 5) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.2F, 1.0F);
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.8F, 1.2F);
            serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 1.2, this.getZ(), 40, 0.6, 0.8, 0.6, 0.15);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.5, 0.5, 0.5, 0.1);
            Component msg = Component.translatable("message.newcolleaguemod.tribute.tier5", claimedProsperity, tributeTierComp)
               .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD});
            player.sendSystemMessage(speaker.copy().append(msg));
         } else if (tributeTier >= 3) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 24, 0.5, 0.5, 0.5, 0.08);
            Component msg = Component.translatable("message.newcolleaguemod.tribute.tier3", tributeTierComp, claimedProsperity)
               .withStyle(new ChatFormatting[]{ChatFormatting.YELLOW, ChatFormatting.BOLD});
            player.sendSystemMessage(speaker.copy().append(msg));
         } else {
            this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 16, 0.4, 0.4, 0.4, 0.05);
            Component msg = Component.translatable("message.newcolleaguemod.tribute.tier1", tributeTierComp, claimedProsperity)
               .withStyle(ChatFormatting.GREEN);
            player.sendSystemMessage(speaker.copy().append(msg));
         }
      }
   }

   public void sendTribeReportToRuler(ServerPlayer player) {
      Level var3;
      if (player != null && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel serverLevel = (ServerLevel)var3;
         List<AbstractTribalEntity> tribe = serverLevel.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(64.0),
            kx -> kx.isAlive() && kx.isOwnedBy(player) && Objects.equals(kx.getTribeName(), this.getTribeName())
         );
         int farmers = 0;
         int hunters = 0;
         int guards = 0;
         int vigilants = 0;
         int builders = 0;
         int sorceresses = 0;
         int alchemists = 0;
         int miners = 0;
         int unassigned = 0;
         int tier2Count = 0;
         int following = 0;
         int guarding = 0;
         int working = 0;

         for (AbstractTribalEntity k : tribe) {
            if (!k.isAnyQueen()) {
               switch (k.getProfession()) {
                  case NONE:
                     unassigned++;
                     break;
                  case FARMER:
                     farmers++;
                     break;
                  case GUARD:
                     guards++;
                     break;
                  case VIGILANT:
                     vigilants++;
                     break;
                  case HUNTER:
                     hunters++;
                     break;
                  case BUILDER:
                     builders++;
                  case CARPENTER:
                  case SCOUT:
                  default:
                     break;
                  case ALCHEMIST:
                     alchemists++;
                     break;
                  case MINER:
                     miners++;
                     break;
                  case SORCERESS:
                     sorceresses++;
               }

               if (k.getProfessionTier() >= 2) {
                  tier2Count++;
               }

               switch (k.getCommandStance()) {
                  case WORK:
                     working++;
                     break;
                  case FOLLOW:
                     following++;
                     break;
                  case GUARD:
                     guarding++;
               }
            }
         }

         player.sendSystemMessage(Component.literal("§6========================================"));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.header", this.getTribeName()));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.ruler", this.getQueenRankComponent(), this.getQueenTitleComponent()));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.village_tier", this.getVillageTier().getIcon(), this.getVillageTier().getDisplayNameComponent()));
         player.sendSystemMessage(
            Component.translatable(
               "report.newcolleaguemod.census.treasury",
               this.getProsperity(),
               getProsperityTributeRatingComponent(this.getProsperity())
            )
         );
         if (this.activeVillageProject != null) {
            Component stateComp = !this.activeVillageProject.isTerraformed()
               ? Component.translatable("report.newcolleaguemod.census.project_terraforming")
               : Component.translatable("report.newcolleaguemod.census.project_building", this.activeVillageProject.getBuildIndex() * 100 / Math.max(1, this.activeVillageProject.getTotalBlocks()));
            player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.project_active", this.activeVillageProject.getDisplayNameComponent(), stateComp));
            if (this.villageProjectMissingItem != null) {
               player.sendSystemMessage(
                  Component.translatable("report.newcolleaguemod.census.project_paused", new ItemStack(this.villageProjectMissingItem).getHoverName())
               );
            }
         } else {
            player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.project_none"));
         }

         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.population", tribe.size()));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.roles1", farmers, hunters, builders));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.roles2", guards, vigilants, miners));
         if (sorceresses > 0 || alchemists > 0) {
            player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.roles3", sorceresses, alchemists));
         }

         if (unassigned > 0) {
            player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.unassigned", unassigned));
         }

         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.veterans", tier2Count));
         player.sendSystemMessage(Component.translatable("report.newcolleaguemod.census.stances", following, guarding, working));
         VillageTierRequirements.TierAuditResult audit = VillageTierRequirements.audit(this);

         for (Component line : audit.toReportLines()) {
            player.sendSystemMessage(line);
         }

         player.sendSystemMessage(Component.literal("§6========================================"));
         this.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
      }
   }

   public boolean proclaimVillageTierAscension(ServerPlayer player) {
      Level var3;
      if (this.isAnyQueen() && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         VillageTierRequirements.TierAuditResult audit = VillageTierRequirements.audit(this);
         MutableComponent speaker = this.getQueenSpeakerComponent();
         if (audit.canAscend && audit.targetTier != null) {
            VillageTier newTier = audit.targetTier;
            this.setVillageTier(newTier);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.5F, 1.0F);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.2F, 1.2F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 40, 1.2, 1.2, 1.2, 0.15);
            Component announcement = Component.translatable(
               "message.newcolleaguemod.ascension.proclaimed",
               Component.literal(newTier.getIcon() + " ").append(newTier.getDisplayNameComponent()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
            ).withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD});
            player.sendSystemMessage(speaker.copy().append(announcement));

            for (ServerPlayer nearby : sl.getPlayers(p -> p.distanceToSqr(this) <= 4096.0)) {
               if (nearby != player) {
                  nearby.sendSystemMessage(speaker.copy().append(announcement));
               }
            }

            return true;
         } else {
            player.sendSystemMessage(speaker.copy().append(Component.translatable("message.newcolleaguemod.ascension.not_met").withStyle(ChatFormatting.RED)));

            for (Component line : audit.toReportLines()) {
               player.sendSystemMessage(line);
            }

            this.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 1.0F);
            return false;
         }
      } else {
         return false;
      }
   }

   public void startPlayerDominanceDuel(Player player) {
      Level var3;
      if (player != null && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel level = (ServerLevel)var3;
         this.playerDuelTargetUUID = player.getUUID();
         this.duelArenaCenter = this.position().add(player.position()).scale(0.5);
         this.unequipHands();
         this.setTarget(player);
         MutableComponent speaker = this.getQueenSpeakerComponent();
         MutableComponent challengeMsg = Component.translatable("message.newcolleaguemod.duel.challenge", this.getQueenRankComponent())
            .withStyle(new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.BOLD});
         player.sendSystemMessage(speaker.copy().append(challengeMsg));
         level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.0F, 1.5F);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0F, 0.8F);
         level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
      }
   }

   public void resolvePlayerDominanceVictory(Player player) {
      Level var3;
      if (player != null && (var3 = this.level()) instanceof ServerLevel) {
         ServerLevel level = (ServerLevel)var3;
         this.playerDuelTargetUUID = null;
         this.duelArenaCenter = null;
         this.setTarget(null);
         this.unequipHands();
         this.setHealth(Math.max(2.0F, this.getHealth()));
         this.heal(8.0F);
         if (getPlayerPrimaryTribe(player).isEmpty()) {
            player.getPersistentData().putString("PlayerOwnedTribe", this.getTribeName());
         }

         this.setOwnerUUID(player.getUUID());
         this.setRebel(false);
         this.setQueen(true);
         this.setProfession(AbstractTribalEntity.KoboldProfession.NONE);
         this.setProsperity(0);
         this.setPersistenceRequired();
         this.updateRulerCustomName();
         this.unequipHands();
         this.purgeWeaponsAndToolsForMagicUser();
         Component speaker = this.getQueenSpeakerComponent();
         Component surrenderMsg = Component.translatable("message.newcolleaguemod.duel.victory_quote")
            .withStyle(new ChatFormatting[]{ChatFormatting.YELLOW, ChatFormatting.BOLD});
         player.sendSystemMessage(speaker.copy().append(surrenderMsg));
         level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.5, this.getZ(), 35, 0.6, 0.6, 0.6, 0.1);
         level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 15, 0.5, 0.5, 0.5, 0.1);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
         level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
         String tribeName = this.getTribeName();
         List<AbstractTribalEntity> subditas = level.getEntitiesOfClass(
            AbstractTribalEntity.class,
            this.getBoundingBox().inflate(128.0),
            k -> !k.isAnyQueen() && k.isAlive() && (tribeName.isEmpty() || k.getTribeName().isEmpty() || k.getTribeName().equals(tribeName))
         );
         if (!subditas.isEmpty()) {
            List<AbstractTribalEntity> rebelCandidates = new ArrayList<>();
            List<AbstractTribalEntity> loyalWorkers = new ArrayList<>();

            for (AbstractTribalEntity subdita : subditas) {
               if (subdita.getTribeName().isEmpty() && !tribeName.isEmpty()) {
                  subdita.setTribeName(tribeName);
               }

               if (subdita.getProfession() != AbstractTribalEntity.KoboldProfession.BUILDER
                  && subdita.getProfession() != AbstractTribalEntity.KoboldProfession.FARMER) {
                  rebelCandidates.add(subdita);
               } else {
                  loyalWorkers.add(subdita);
               }
            }

            for (AbstractTribalEntity worker : loyalWorkers) {
               worker.setRebel(false);
               worker.setOwnerUUID(player.getUUID());
               worker.setProfessionTier(1);
               worker.setProfessionXP(0);
               worker.setTarget(null);
               worker.setLastHurtByMob(null);
               worker.unequipHands();
               worker.setCommandStance(AbstractTribalEntity.CommandStance.WORK);
               worker.updateRulerCustomName();
               level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worker.getX(), worker.getY() + 1.2, worker.getZ(), 16, 0.4, 0.4, 0.4, 0.05);
               level.sendParticles(ParticleTypes.HEART, worker.getX(), worker.getY() + 1.2, worker.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
               level.playSound(null, worker.getX(), worker.getY(), worker.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 0.9F, 1.1F);
            }

            int actualRebels = 0;
            if (!rebelCandidates.isEmpty()) {
               List<AbstractTribalEntity> shuffled = new ArrayList<>(rebelCandidates);
               Collections.shuffle(shuffled, new Random(level.getRandom().nextLong()));
               int totalCandidates = shuffled.size();
               int numRebels;
               if (totalCandidates <= 2) {
                  numRebels = level.getRandom().nextFloat() < 0.25F ? 1 : 0;
               } else if (totalCandidates <= 4) {
                  numRebels = 1;
               } else {
                  numRebels = Math.max(1, (int)Math.round(totalCandidates * 0.2));
               }

               for (int i = 0; i < totalCandidates; i++) {
                  AbstractTribalEntity subdita = shuffled.get(i);
                  if (i < numRebels) {
                     subdita.setRebel(true);
                     subdita.setOwnerUUID(null);
                     subdita.setTarget(null);
                     subdita.setLastHurtByMob(null);
                     subdita.unequipHands();
                     subdita.setCustomName(Component.translatable("entity_name.newcolleaguemod.rebel_role", subdita.getProfession().getDisplayNameComponent()).withStyle(ChatFormatting.RED));
                     subdita.setCustomNameVisible(true);
                     actualRebels++;
                     level.sendParticles(ParticleTypes.ANGRY_VILLAGER, subdita.getX(), subdita.getY() + 1.2, subdita.getZ(), 14, 0.4, 0.4, 0.4, 0.05);
                     level.playSound(null, subdita.getX(), subdita.getY(), subdita.getZ(), ModSounds.KOBOLD_DENY.get(), SoundSource.NEUTRAL, 1.0F, 0.9F);
                  } else {
                     subdita.setRebel(false);
                     subdita.setOwnerUUID(player.getUUID());
                     subdita.setProfessionTier(1);
                     subdita.setProfessionXP(0);
                     subdita.setTarget(null);
                     subdita.setLastHurtByMob(null);
                     subdita.unequipHands();
                     subdita.updateRulerCustomName();
                     level.sendParticles(ParticleTypes.HAPPY_VILLAGER, subdita.getX(), subdita.getY() + 1.2, subdita.getZ(), 16, 0.4, 0.4, 0.4, 0.05);
                     level.sendParticles(ParticleTypes.HEART, subdita.getX(), subdita.getY() + 1.2, subdita.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
                     level.playSound(null, subdita.getX(), subdita.getY(), subdita.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 0.9F, 1.1F);
                  }
               }
            }

            if (actualRebels > 0) {
               player.sendSystemMessage(
                  Component.translatable("message.newcolleaguemod.duel.rebels_risen", actualRebels)
                     .withStyle(new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.ITALIC})
               );
            } else {
               player.sendSystemMessage(Component.translatable("message.newcolleaguemod.duel.all_loyal").withStyle(ChatFormatting.GREEN));
            }
         }

         BaculoItem.upgradePlayerStaff(player, 2);
      }
   }

   public static int resetTribeOwnership(ServerPlayer player, double radius) {
      ServerLevel var4;
      if (player != null && (var4 = player.level()) instanceof ServerLevel) {
         ServerLevel level = var4;
         AABB box = player.getBoundingBox().inflate(radius);
         List<AbstractTribalEntity> nearbyKobolds = level.getEntitiesOfClass(AbstractTribalEntity.class, box, LivingEntity::isAlive);
         if (nearbyKobolds.isEmpty()) {
            return 0;
         }

         Set<String> affectedTribes = new HashSet<>();
         int count = 0;

         for (AbstractTribalEntity k : nearbyKobolds) {
            k.setOwnerUUID(null);
            k.setRebel(false);
            k.setTarget(null);
            k.unequipHands();
            k.setCustomName(null);
            k.setCustomNameVisible(false);
            if (k.hasTribe()) {
               affectedTribes.add(k.getTribeName());
            }

            if (k.isAnyQueen()) {
               k.setPlayerDuelTargetUUID(null);
               k.setHealth(k.getMaxHealth());
               k.setPacifistRouteChosen(false);
               k.resetPacifistTrades();
            }

            count++;
         }

         if (!affectedTribes.isEmpty()) {
            for (AbstractTribalEntity k : level.getEntitiesOfClass(
               AbstractTribalEntity.class, player.getBoundingBox().inflate(256.0), kx -> kx.isAlive() && affectedTribes.contains(kx.getTribeName())
            )) {
               k.setOwnerUUID(null);
               k.setRebel(false);
               k.setTarget(null);
               k.unequipHands();
               k.setCustomName(null);
               k.setCustomNameVisible(false);
               if (k.isAnyQueen()) {
                  k.setPlayerDuelTargetUUID(null);
                  k.setHealth(k.getMaxHealth());
                  k.setPacifistRouteChosen(false);
                  k.resetPacifistTrades();
               }
            }
         }

         for (String tribe : affectedTribes) {
            String norm = tribe.toLowerCase().replace(" ", "_");
            player.removeTag("kobold_met_tribe_" + norm);
            player.removeTag("kobold_teacher_tribe_" + norm);
         }

         return count;
      } else {
         return 0;
      }
   }

   public static @Nullable Player findNearbyBaculoPlayer(AbstractTribalEntity mob, double radius) {
      if (mob.level().isClientSide()) {
         return null;
      }

      List<Player> players = mob.level()
         .getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(radius), px -> px.isAlive() && !px.isSpectator() && mob.isReveringBaculoHolder(px));
      if (players.isEmpty()) {
         return null;
      }

      Player best = null;
      double bestDistSq = Double.MAX_VALUE;

      for (Player p : players) {
         double dSq = mob.distanceToSqr(p);
         if (mob.hasLineOfSight(p) && dSq < bestDistSq) {
            bestDistSq = dSq;
            best = p;
         }
      }

      return best;
   }

   public boolean hasItemInInventory(Item item) {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(item)) {
            return true;
         }
      }

      return false;
   }

   public static boolean canBreedAnimal(AbstractTribalEntity kobold, Animal animal) {
      if (kobold.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER) {
         if (animal instanceof Cow || animal instanceof Sheep) {
            return kobold.getFarmerSurplusForFeeding(Items.WHEAT) > 0;
         } else if (animal instanceof Pig) {
            return kobold.getFarmerSurplusForFeeding(Items.CARROT) > 0
               || kobold.getFarmerSurplusForFeeding(Items.POTATO) > 0
               || kobold.getFarmerSurplusForFeeding(Items.BEETROOT) > 0;
         } else if (animal instanceof Chicken) {
            return kobold.getFarmerSurplusForFeeding(Items.WHEAT_SEEDS) > 0
               || kobold.getFarmerSurplusForFeeding(Items.BEETROOT_SEEDS) > 0
               || kobold.getFarmerSurplusForFeeding(Items.MELON_SEEDS) > 0
               || kobold.getFarmerSurplusForFeeding(Items.PUMPKIN_SEEDS) > 0;
         } else if (animal instanceof Rabbit) {
            return kobold.getFarmerSurplusForFeeding(Items.CARROT) > 0
               || kobold.getFarmerSurplusForFeeding(Items.GOLDEN_CARROT) > 0;
         }
         return false;
      }

      if (animal instanceof Cow || animal instanceof Sheep) {
         return kobold.getWheatCount() > 0;
      } else if (animal instanceof Pig) {
         return kobold.hasItemInInventory(Items.CARROT) || kobold.hasItemInInventory(Items.POTATO) || kobold.hasItemInInventory(Items.BEETROOT);
      } else if (animal instanceof Chicken) {
         return kobold.hasPureSeedsInInventory();
      } else {
         return !(animal instanceof Rabbit)
            ? false
            : kobold.hasItemInInventory(Items.CARROT) || kobold.hasItemInInventory(Items.GOLDEN_CARROT) || kobold.hasItemInInventory(Items.DANDELION);
      }
   }

   public static boolean tryFeedAnimal(AbstractTribalEntity kobold, Animal animal) {
      Item feedItem = null;
      boolean isFarmer = kobold.getProfession() == AbstractTribalEntity.KoboldProfession.FARMER;

      if (isFarmer) {
         if (animal instanceof Cow || animal instanceof Sheep) {
            if (kobold.getFarmerSurplusForFeeding(Items.WHEAT) > 0) {
               feedItem = Items.WHEAT;
            }
         } else if (animal instanceof Pig) {
            if (kobold.getFarmerSurplusForFeeding(Items.CARROT) > 0) {
               feedItem = Items.CARROT;
            } else if (kobold.getFarmerSurplusForFeeding(Items.POTATO) > 0) {
               feedItem = Items.POTATO;
            } else if (kobold.getFarmerSurplusForFeeding(Items.BEETROOT) > 0) {
               feedItem = Items.BEETROOT;
            }
         } else if (animal instanceof Chicken) {
            if (kobold.getFarmerSurplusForFeeding(Items.WHEAT_SEEDS) > 0) {
               feedItem = Items.WHEAT_SEEDS;
            } else if (kobold.getFarmerSurplusForFeeding(Items.BEETROOT_SEEDS) > 0) {
               feedItem = Items.BEETROOT_SEEDS;
            } else if (kobold.getFarmerSurplusForFeeding(Items.MELON_SEEDS) > 0) {
               feedItem = Items.MELON_SEEDS;
            } else if (kobold.getFarmerSurplusForFeeding(Items.PUMPKIN_SEEDS) > 0) {
               feedItem = Items.PUMPKIN_SEEDS;
            }
         } else if (animal instanceof Rabbit) {
            if (kobold.getFarmerSurplusForFeeding(Items.CARROT) > 0) {
               feedItem = Items.CARROT;
            } else if (kobold.getFarmerSurplusForFeeding(Items.GOLDEN_CARROT) > 0) {
               feedItem = Items.GOLDEN_CARROT;
            }
         }
      } else {
         if (!(animal instanceof Cow) && !(animal instanceof Sheep)) {
            if (animal instanceof Pig) {
               if (kobold.hasItemInInventory(Items.CARROT)) {
                  feedItem = Items.CARROT;
               } else if (kobold.hasItemInInventory(Items.POTATO)) {
                  feedItem = Items.POTATO;
               } else if (kobold.hasItemInInventory(Items.BEETROOT)) {
                  feedItem = Items.BEETROOT;
               }
            } else if (animal instanceof Chicken) {
               if (kobold.hasItemInInventory(Items.WHEAT_SEEDS)) {
                  feedItem = Items.WHEAT_SEEDS;
               } else if (kobold.hasItemInInventory(Items.BEETROOT_SEEDS)) {
                  feedItem = Items.BEETROOT_SEEDS;
               }
            } else if (animal instanceof Rabbit) {
               if (kobold.hasItemInInventory(Items.CARROT)) {
                  feedItem = Items.CARROT;
               } else if (kobold.hasItemInInventory(Items.GOLDEN_CARROT)) {
                  feedItem = Items.GOLDEN_CARROT;
               }
            }
         } else if (kobold.getWheatCount() > 0) {
            feedItem = Items.WHEAT;
         }
      }

      if (feedItem != null) {
         kobold.shrinkItemInInventory(feedItem, 1);
         if (isFarmer) {
            kobold.recordFarmerFeedUsed(feedItem, 1);
         }
         animal.setInLove(null);
         kobold.playSound((SoundEvent)SoundEvents.GENERIC_EAT.value(), 0.8F, 1.2F);
         Level var4;
         if ((var4 = kobold.level()) instanceof ServerLevel) {
            ServerLevel sl = (ServerLevel)var4;
            sl.sendParticles(ParticleTypes.HEART, animal.getX(), animal.getY() + 0.8, animal.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean consumeItem(Item item, int count) {
      if (!this.hasItemInInventory(item)) {
         return false;
      }

      this.shrinkItemInInventory(item, count);
      return true;
   }

   public boolean hasPickaxe() {
      for (int i = 0; i < this.inventory.getContainerSize(); i++) {
         ItemStack stack = this.inventory.getItem(i);
         if (stack.is(ItemTags.PICKAXES)) {
            return true;
         }
      }

      return this.getMainHandItem().is(ItemTags.PICKAXES) || this.getOffhandItem().is(ItemTags.PICKAXES);
   }

   public void damagePickaxe(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (held.is(ItemTags.PICKAXES)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (stack.is(ItemTags.PICKAXES)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageAxe(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (held.is(ItemTags.AXES)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (stack.is(ItemTags.AXES)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageShovel(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (held.is(ItemTags.SHOVELS)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (stack.is(ItemTags.SHOVELS)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageHoe(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (isHoe(held)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isHoe(stack)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageRangedWeapon(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (isRangedWeapon(held)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isRangedWeapon(stack)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageMeleeWeapon(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack held = this.getMainHandItem();
         if (isMeleeWeapon(held) && !held.isEmpty()) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isMeleeWeapon(stack) && !stack.isEmpty()) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public void damageShield(int amount) {
      if (this.getProfessionTier() >= 2) {
         int tier = this.getProfessionTier();
         float saveChance = tier >= 4 ? 0.5F : (tier == 3 ? 0.35F : 0.2F);
         if (this.random.nextFloat() < saveChance) {
            return;
         }
      }

      Level var3;
      if ((var3 = this.level()) instanceof ServerLevel) {
         ServerLevel sl = (ServerLevel)var3;
         ItemStack off = this.getOffhandItem();
         if (isShield(off)) {
            off.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         ItemStack held = this.getMainHandItem();
         if (isShield(held)) {
            held.hurtAndBreak(amount, sl, null, item -> {});
            return;
         }

         for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            ItemStack stack = this.inventory.getItem(i);
            if (isShield(stack)) {
               stack.hurtAndBreak(amount, sl, null, item -> {});
               return;
            }
         }
      }
   }

   public @Nullable BlockPos getMiningZonePos() {
      if (this.miningZonePos != null) {
         return this.miningZonePos;
      }

      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      return queen != null && queen != this && queen.miningZonePos != null ? queen.miningZonePos : null;
   }

   public void setMiningZonePos(@Nullable BlockPos pos) {
      this.miningZonePos = pos;
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      if (queen != null && queen != this) {
         queen.miningZonePos = pos;
      }
   }

   public MinerMiningMode getMiningMode() {
      return this.minerMiningMode;
   }

   public void setMiningMode(MinerMiningMode mode) {
      this.minerMiningMode = mode != null ? mode : MinerMiningMode.STRUCTURED;
   }

   public MinerTargetResource getMiningTarget() {
      return this.minerTargetResource;
   }

   public void setMiningTarget(MinerTargetResource target) {
      this.minerTargetResource = target != null ? target : MinerTargetResource.ALL;
   }

   public boolean isPosInsideAnyOccupiedPlot(int x, int z) {
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      if (queen != null) {
         for (NbtStructureLoader.VillagePlot plot : queen.getOccupiedVillagePlots()) {
            if (plot.contains(x, z)) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean isPosNearAnyVillagePlot(int x, int z, int buffer) {
      AbstractTribalEntity queen = this.isAnyQueen() ? this : this.getTribeQueen();
      if (queen != null) {
         for (NbtStructureLoader.VillagePlot plot : queen.getOccupiedVillagePlots()) {
            if (x >= plot.minX() - buffer && x <= plot.maxX() + buffer && z >= plot.minZ() - buffer && z <= plot.maxZ() + buffer) {
               return true;
            }
         }
      }

      BlockPos center = this.campCenterPos != null ? this.campCenterPos : (queen != null ? queen.campCenterPos : null);
      if (center != null) {
         double distSq = (double)(x - center.getX()) * (x - center.getX()) + (double)(z - center.getZ()) * (z - center.getZ());
         int minSafeRadius = 36 + buffer;
         if (distSq < (double)minSafeRadius * minSafeRadius) {
            return true;
         }
      }

      return false;
   }

   public boolean canAttack(LivingEntity target) {
      if (this.isSpectatingDuel()) {
         return false;
      } else if (target instanceof AbstractTribalEntity targetKobold && targetKobold.isSpectatingDuel()) {
         return false;
      } else {
         if (target instanceof Creeper && !this.canEngageCreeper()) {
            return false;
         }

         if (target instanceof Enderman && !this.canEngageEnderman()) {
            return false;
         }

         if (target instanceof Player player) {
            if (this.isInPlayerDuelWith(player)) {
               return !player.isSpectator();
            }

            if (this.isOwnedBy(player) && !this.isRebel()) {
               return false;
            }

            if (this.isRebel()) {
               if (!player.isSpectator() && !player.isCreative()) {
                  if (isHoldingBaculo(player)) {
                     return false;
                  }

                  if (this.reprimandedCooldown > 0) {
                     return false;
                  }

                  if (!(this.distanceToSqr(player) <= 12.25) && this.getTarget() != player && this.getLastHurtByMob() != player) {
                     return false;
                  }

                  return true;
               }

               return false;
            }

            if (this.isReveringBaculoHolder(player)) {
               return false;
            }
         }

         if (target instanceof com.newcolleague.mod.entity.boss.AbstractBossBeastEntity beast) {
            if (beast.isTame() && this.isOwned() && this.getOwnerUUID() != null) {
               var ownerRef = beast.getOwnerReference();
               if (ownerRef != null && this.getOwnerUUID().equals(ownerRef.getUUID())) {
                  return false;
               }
            }
         }

         return target instanceof AbstractTribalEntity otherKobold ? this.canFightKobold(otherKobold) : super.canAttack(target);
      }
   }

   public void setTarget(@Nullable LivingEntity target) {
      if (target != null && !this.canAttack(target)) {
         super.setTarget(null);
      } else if (this.isSpectatingDuel()) {
         super.setTarget(null);
      } else if (target instanceof AbstractTribalEntity targetKobold && targetKobold.isSpectatingDuel()) {
         super.setTarget(null);
      } else {
         if (target instanceof Player player) {
            if (this.isInPlayerDuelWith(player)) {
               super.setTarget(player.isSpectator() ? null : target);
               return;
            }

            if (this.isOwnedBy(player) && !this.isRebel()) {
               super.setTarget(null);
               return;
            }

            if (this.isRebel()) {
               if (!player.isSpectator() && !player.isCreative() && !isHoldingBaculo(player) && this.reprimandedCooldown <= 0) {
                  super.setTarget(target);
                  return;
               }

               super.setTarget(null);
               return;
            }

            if (this.isReveringBaculoHolder(player)) {
               super.setTarget(null);
               return;
            }
         }

         if (target instanceof AbstractTribalEntity otherKobold && !this.canFightKobold(otherKobold)) {
            super.setTarget(null);
         } else {
            super.setTarget(target);
         }
      }
   }

   protected boolean considersEntityAsAlly(Entity other) {
      if (other instanceof Player player && this.isOwnedBy(player) && !this.isRebel()) {
         return true;
      } else {
         return other instanceof AbstractTribalEntity otherKobold ? !this.canFightKobold(otherKobold) : super.considersEntityAsAlly(other);
      }
   }

   public boolean doHurtTarget(ServerLevel level, Entity target) {
      if (target instanceof AbstractTribalEntity otherKobold && !this.canFightKobold(otherKobold)) {
         return false;
      } else {
         this.swingForAttack(InteractionHand.MAIN_HAND);
         this.addExhaustion(0.3F);
         float damage = (float)this.getAttributeValue(Attributes.ATTACK_DAMAGE);
         ItemStack weapon = this.getMainHandItem();
         if (this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD && isMeleeWeapon(weapon)) {
            int tier = this.getProfessionTier();
            float guardMult = tier >= 4 ? 1.5F : (tier == 3 ? 1.3F : (tier == 2 ? 1.15F : 1.05F));
            damage *= guardMult;
            if (tier >= 3) {
               if (isAxe(weapon)) {
                  damage *= 1.2F;
                  if (target instanceof LivingEntity livingTarget && livingTarget.isBlocking()) {
                     ItemStack blockItem = livingTarget.getUseItem();
                     livingTarget.stopUsingItem();
                     if (livingTarget instanceof Player p && !blockItem.isEmpty()) {
                        p.getCooldowns().addCooldown(blockItem, 100);
                     }

                     level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.0F, 0.9F);
                     level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
                  }
               } else if (isTrident(weapon)) {
                  if (target instanceof LivingEntity livingTarget && livingTarget.getArmorValue() > 0) {
                     damage += livingTarget.getArmorValue() * 0.25F;
                  }

                  if (this.isInWaterOrRain()) {
                     damage *= 1.25F;
                     level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY() + 0.8, target.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
                  }
               }
            }
         } else if (this.getProfessionTier() >= 2) {
            damage *= 1.15F;
         }

         DamageSource damageSource = this.damageSources().mobAttack(this);
         damage = EnchantmentHelper.modifyDamage(level, this.getWeaponItem(), target, damageSource, damage);
         boolean flag = target.hurtServer(level, damageSource, damage);
         if (flag) {
            if (this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD) {
               this.addProfessionXP(1);
               this.damageMeleeWeapon(1);
               if (this.getProfessionTier() >= 4 && target instanceof LivingEntity livingTarget) {
                  livingTarget.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                  if (isMace(weapon)) {
                     livingTarget.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                  }
               }
            }

            float knockback = this.getKnockback(target, damageSource);
            if (knockback > 0.0F && target instanceof LivingEntity livingentity) {
               livingentity.knockback(
                  knockback * 0.5F,
                  Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                  -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0)),
                  damageSource,
                  damage
               );
               this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }

            EnchantmentHelper.doPostAttackEffects(level, target, damageSource);
            this.setLastHurtMob(target);
            this.playAttackSound();
         }

         return flag;
      }
   }

   public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.VIGILANT
         && this.getProfessionTier() >= 2
         && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         int tier = this.getProfessionTier();
         float dodgeChance = tier >= 4 ? 0.35F : (tier == 3 ? 0.25F : 0.15F);
         if (this.random.nextFloat() < dodgeChance) {
            this.addProfessionXP(3);
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.5, this.getZ(), 8, 0.2, 0.3, 0.2, 0.05);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.8F, 1.4F);
            if (tier >= 4) {
               this.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1));
            }

            return false;
         }
      }

      if (this.isBlocking() && this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD) {
         this.addProfessionXP(2);
         this.damageShield(1);
         if (this.getProfessionTier() >= 4) {
            if (damageSource.getEntity() instanceof LivingEntity attackerEntity) {
               attackerEntity.knockback(0.6, this.getX() - attackerEntity.getX(), this.getZ() - attackerEntity.getZ(), damageSource, 0.0F);
            }

            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 1));
            level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
         }
      }

      if (this.getProfession() == AbstractTribalEntity.KoboldProfession.GUARD) {
         int tier = this.getProfessionTier();
         float guardReduction = tier >= 4 ? 0.6F : (tier == 3 ? 0.75F : (tier == 2 ? 0.85F : 0.95F));
         amount *= guardReduction;
      } else if (this.getProfessionTier() >= 2) {
         amount *= 0.85F;
      }

      if (this.isSpectatingDuel()) {
         level.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 0.8, this.getZ(), 6, 0.2, 0.3, 0.2, 0.05);
         level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 0.5, this.getZ(), 4, 0.15, 0.2, 0.15, 0.02);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.4F, 1.8F);
         return false;
      }

      if (this.isDownedQueen()) {
         if (!this.isMarkedForExecution()) {
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 0.8, this.getZ(), 8, 0.25, 0.3, 0.25, 0.05);
            level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 0.5, this.getZ(), 5, 0.15, 0.2, 0.15, 0.02);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.5F, 1.6F);
            return false;
         } else {
            return super.hurtServer(level, damageSource, amount);
         }
      } else {
         Entity var5;
         if ((var5 = damageSource.getEntity()) instanceof AbstractTribalEntity) {
            AbstractTribalEntity koboldAttacker = (AbstractTribalEntity)var5;
            if (!this.canFightKobold(koboldAttacker)) {
               if (koboldAttacker.isAnyQueen()
                  && koboldAttacker.isOwned()
                  && this.isRebel()
                  && (this.getTribeName().equals(koboldAttacker.getTribeName()) || this.distanceToSqr(koboldAttacker) <= 4096.0)
                  && koboldAttacker.getMainHandItem().isEmpty()
                  && amount <= 1.0F) {
                  boolean hurt = super.hurtServer(level, damageSource, amount);
                  this.setTarget(null);
                  return hurt;
               }

               if (this.isAnyQueen() && this.isOwned() && koboldAttacker.isRebel()) {
                  this.setReprimandCooldown(0);
                  this.setForcedReprimandTarget(koboldAttacker);
               }

               return false;
            }
         }

         Entity var7;
         if ((var7 = damageSource.getEntity()) instanceof Player) {
            Player player = (Player)var7;
            if (this.isOwnedBy(player) && !this.isRebel()) {
               return false;
            }
         }

         if (this.isInPlayerDuel()) {
            Player duelPlayer = this.getPlayerDuelTarget();
            if (this.getHealth() <= 2.0F || this.getHealth() - amount <= 2.0F) {
               Player var10000;
               if (duelPlayer != null) {
                  var10000 = duelPlayer;
               } else {
                  Entity var19;
                  if ((var19 = damageSource.getEntity()) instanceof Player) {
                     Player p = (Player)var19;
                     var10000 = p;
                  } else {
                     var10000 = null;
                  }
               }

               Player winner = var10000;
               if (winner != null && doesPlayerOwnAnyTribe(winner)) {
                  this.enterDownedQueenState(winner);
                  return false;
               }

               this.setHealth(2.0F);
               if (winner != null) {
                  this.resolvePlayerDominanceVictory(winner);
               }

               return false;
            }
         }

         this.addExhaustion(0.2F);
         boolean wasSleeping = this.isSleeping();
         if (wasSleeping) {
            this.stopSleeping();
            this.sleepCooldown = 100;
            if (this.doesAssignedArmorStandHaveArmor()) {
               this.needsArmorRetrieval = true;
            }

            Entity p;
            if ((p = damageSource.getEntity()) instanceof LivingEntity) {
               LivingEntity attacker = (LivingEntity)p;
               if (attacker.isAlive() && !this.isInQueenDuel() && !this.isInPlayerDuel()) {
                  if (attacker instanceof AbstractTribalEntity koboldAttacker) {
                     if (this.canFightKobold(koboldAttacker)) {
                        this.setTarget(koboldAttacker);
                     }
                  } else if (this.canAttack(attacker)) {
                     this.setTarget(attacker);
                  }
               }
            }
         } else {
            Entity var17;
            if (!this.isInQueenDuel() && !this.isInPlayerDuel() && (var17 = damageSource.getEntity()) instanceof AbstractTribalEntity) {
               AbstractTribalEntity koboldAttacker = (AbstractTribalEntity)var17;
               if (koboldAttacker.isAlive() && this.canFightKobold(koboldAttacker)) {
                  this.setTarget(koboldAttacker);
               }
            }
         }

         boolean hurt = super.hurtServer(level, damageSource, amount);
         if (wasSleeping || this.sleepCooldown > 0) {
            this.sleepCooldown = 100;
         }

         return hurt;
      }
   }

   protected void addAdditionalSaveData(ValueOutput output) {
      super.addAdditionalSaveData(output);
      output.putBoolean("IsQueen", this.isQueen());
      output.putInt("VillageTierLevel", this.getVillageTier().getLevel());
      output.putString("TribeName", this.getTribeName());
      output.putInt("TribeVariant", this.getTribeVariant());
      output.putBoolean("IsRebel", this.isRebel());
      output.putBoolean("IsPurging", this.isPurging());
      output.putBoolean("IsInPowerStruggle", this.isInPowerStruggle());
      output.putBoolean("IsSurvivorQueen", this.isSurvivorQueen());
      output.putBoolean("IsDownedQueen", this.isDownedQueen());
      output.putBoolean("IsMarkedForExecution", this.isMarkedForExecution());
      output.putString("Profession", this.getProfession().name());
      output.putInt("FoodLevel", this.getFoodLevel());
      output.putFloat("Saturation", this.getSaturationLevel());
      output.putFloat("Exhaustion", this.exhaustionLevel);
      output.putInt("EatCooldown", this.eatCooldown);
      if (this.getOwnerUUID() != null) {
         output.putString("OwnerUUID", this.getOwnerUUID().toString());
      }

      this.inventory.storeAsItemList(output.list("Inventory", ItemStack.CODEC));
      output.putBoolean("NeedsMorningWalk", this.needsMorningWalk);
      output.putInt("SleepCooldown", this.sleepCooldown);
      output.putInt("FestivalTicks", this.inaugurationFestivalTicks);
      if (this.inaugurationCenterPos != null) {
         output.putInt("FestivalCenterX", this.inaugurationCenterPos.getX());
         output.putInt("FestivalCenterY", this.inaugurationCenterPos.getY());
         output.putInt("FestivalCenterZ", this.inaugurationCenterPos.getZ());
         output.putString("FestivalStructName", this.inaugurationStructureName);
      }

      if (this.assignedBedPos != null) {
         output.putBoolean("HasAssignedBed", true);
         output.putInt("BedX", this.assignedBedPos.getX());
         output.putInt("BedY", this.assignedBedPos.getY());
         output.putInt("BedZ", this.assignedBedPos.getZ());
      } else {
         output.putBoolean("HasAssignedBed", false);
      }

      if (this.assignedArmorStandUUID != null) {
         output.putBoolean("HasAssignedArmorStand", true);
         output.putString("ArmorStandUUID", this.assignedArmorStandUUID.toString());
      } else {
         output.putBoolean("HasAssignedArmorStand", false);
      }

      output.putBoolean("NeedsArmorRetrieval", this.needsArmorRetrieval);
      output.putInt("ReprimandCooldown", this.reprimandCooldown);
      output.putInt("ReprimandedCooldown", this.reprimandedCooldown);
      output.putBoolean("WitnessedBaculo", this.hasTribeWitnessedBaculo());
      output.putInt("BaculoStareCooldown", this.baculoStareCooldown);
      output.putBoolean("PacifistRouteChosen", this.pacifistRouteChosen);
      output.putInt("CompletedPacifistTrades", this.completedPacifistTrades);
      if (this.pacifistOffers != null) {
         output.store("Offers", MerchantOffers.CODEC, this.pacifistOffers);
      }

      output.putString("CommandStance", this.getCommandStance().name());
      output.putString("CustomGivenName", this.getCustomGivenName());
      output.putInt("ProfessionTier", this.getProfessionTier());
      output.putInt("ProfessionXP", this.getProfessionXP());
      output.putInt("WeaponSpecialty", this.getWeaponSpecialty().ordinal());
      output.putLong("LastTributeTime", this.lastTributeTime);
      output.putLong("LastGreetedDay", this.lastGreetedDay);
      if (this.guardPosition != null) {
         output.putBoolean("HasGuardPos", true);
         output.putInt("GuardX", this.guardPosition.getX());
         output.putInt("GuardY", this.guardPosition.getY());
         output.putInt("GuardZ", this.guardPosition.getZ());
      } else {
         output.putBoolean("HasGuardPos", false);
      }

      output.putInt("Prosperity", this.getProsperity());
      output.putInt("DesignatedBuilderCount", this.designatedBuilderCount);
      output.putBoolean("AutonomousBuildingEnabled", this.autonomousBuildingEnabled);
      output.putBoolean("CanTillWildLand", this.canTillWildLand);
      output.putString("MinerMiningMode", this.minerMiningMode.name());
      output.putString("MinerTargetResource", this.minerTargetResource.name());
      if (!this.pendingExpeditionItems.isEmpty()) {
         output.store("PendingExpeditionItems", ItemStack.CODEC.listOf(), new ArrayList<>(this.pendingExpeditionItems));
      }
      if (this.pendingExpeditionTarget != null) {
         output.putString("PendingExpeditionTarget", this.pendingExpeditionTarget.name());
      }
      output.putBoolean("PendingExpeditionDriedGhast", this.pendingExpeditionDriedGhast);
      if (this.designatedAttackCreepers != null) {
         output.putBoolean("HasCreeperDirective", true);
         output.putBoolean("DesignatedAttackCreepers", this.designatedAttackCreepers);
      }

      if (this.designatedAttackEndermans != null) {
         output.putBoolean("HasEndermanDirective", true);
         output.putBoolean("DesignatedAttackEndermans", this.designatedAttackEndermans);
      }

      output.putInt("BuiltStructuresCount", this.builtStructuresCount);
      output.putInt("BuiltTentsCount", this.builtTentsCount);
      output.putInt("BuiltFarmsCount", this.builtFarmsCount);
      output.putInt("BuiltStorehousesCount", this.builtStorehousesCount);
      output.putInt("BuiltWatchtowersCount", this.builtWatchtowersCount);
      if (this.villageOrientationAngle != null) {
         output.putInt("VillageOrientationAngle", this.villageOrientationAngle);
      }

      output.putInt("OccupiedPlotsCount", this.occupiedVillagePlots.size());

      for (int i = 0; i < this.occupiedVillagePlots.size(); i++) {
         NbtStructureLoader.VillagePlot plot = this.occupiedVillagePlots.get(i);
         output.putInt("Plot_" + i + "_minX", plot.minX());
         output.putInt("Plot_" + i + "_minZ", plot.minZ());
         output.putInt("Plot_" + i + "_maxX", plot.maxX());
         output.putInt("Plot_" + i + "_maxZ", plot.maxZ());
         if (plot.structureType() != null) {
            output.putString("Plot_" + i + "_type", plot.structureType().name());
         }
      }

      if (this.campCenterPos != null) {
         output.putBoolean("HasCampCenter", true);
         output.putInt("CampCenterX", this.campCenterPos.getX());
         output.putInt("CampCenterY", this.campCenterPos.getY());
         output.putInt("CampCenterZ", this.campCenterPos.getZ());
      } else {
         output.putBoolean("HasCampCenter", false);
      }

      if (this.miningZonePos != null) {
         output.putBoolean("HasMiningZone", true);
         output.putInt("MiningZoneX", this.miningZonePos.getX());
         output.putInt("MiningZoneY", this.miningZonePos.getY());
         output.putInt("MiningZoneZ", this.miningZonePos.getZ());
      } else {
         output.putBoolean("HasMiningZone", false);
      }

      if (this.activeVillageProject != null) {
         output.putBoolean("HasActiveProject", true);
         output.putString("ProjectType", this.activeVillageProject.getStructureType().name());
         output.putInt("ProjectVariant", this.activeVillageProject.getVariant().getId());
         output.putInt("ProjectOriginX", this.activeVillageProject.getOrigin().getX());
         output.putInt("ProjectOriginY", this.activeVillageProject.getOrigin().getY());
         output.putInt("ProjectOriginZ", this.activeVillageProject.getOrigin().getZ());
         output.putBoolean("ProjectTerraformed", this.activeVillageProject.isTerraformed());
         output.putInt("ProjectBuildIndex", this.activeVillageProject.getBuildIndex());
      } else {
         output.putBoolean("HasActiveProject", false);
      }

      if (this.avengeQueenKillerUUID != null) {
         output.putString("AvengeQueenKillerUUID", this.avengeQueenKillerUUID.toString());
      }

      output.putInt("PowerStruggleDelayTicks", this.powerStruggleDelayTicks);
      if (this.pendingPowerStruggleTribe != null) {
         output.putString("PendingPowerStruggleTribe", this.pendingPowerStruggleTribe);
      }

      if (this.pendingPowerStruggleCenter != null) {
         output.putBoolean("HasPendingPowerStruggleCenter", true);
         output.putDouble("PendingCenterX", this.pendingPowerStruggleCenter.x);
         output.putDouble("PendingCenterY", this.pendingPowerStruggleCenter.y);
         output.putDouble("PendingCenterZ", this.pendingPowerStruggleCenter.z);
      } else {
         output.putBoolean("HasPendingPowerStruggleCenter", false);
      }

      output.putBoolean("IsReincarnating", this.isReincarnating());
      output.putInt("ReincarnationTicks", this.reincarnationTicksRemaining);
      if (this.pendingReincarnatedQueenRank != null) {
         output.putString("PendingReincarnatedQueenRank", this.pendingReincarnatedQueenRank);
      }
      if (this.pendingReincarnatedQueenName != null) {
         output.putString("PendingReincarnatedQueenName", this.pendingReincarnatedQueenName);
      }

      if (this.reincarnationInitiatorPlayerUUID != null) {
         output.putString("ReincarnationInitiatorUUID", this.reincarnationInitiatorPlayerUUID.toString());
      }

      StringBuilder surplusSb = new StringBuilder();
      for (Map.Entry<Item, FarmerSurplusRecord> entry : this.farmerSurplusTracker.entrySet()) {
         FarmerSurplusRecord rec = entry.getValue();
         if (rec.compostUsed > 0 || rec.feedUsed > 0 || rec.storeUsed > 0) {
            if (surplusSb.length() > 0) surplusSb.append(';');
            surplusSb.append(BuiltInRegistries.ITEM.getKey(entry.getKey()).toString())
                     .append(':').append(rec.compostUsed)
                     .append(':').append(rec.feedUsed)
                     .append(':').append(rec.storeUsed);
         }
      }
      if (surplusSb.length() > 0) {
         output.putString("FarmerSurplusData", surplusSb.toString());
      }
   }

   protected void readAdditionalSaveData(ValueInput input) {
      super.readAdditionalSaveData(input);
      this.setQueen(input.getBooleanOr("IsQueen", false));
      this.entityData.set(DATA_VILLAGE_TIER, input.getIntOr("VillageTierLevel", 1));
      this.setTribeName(input.getStringOr("TribeName", ""));
      this.setTribeVariant(input.getIntOr("TribeVariant", 0));
      this.setRebel(input.getBooleanOr("IsRebel", false));
      this.setPurging(input.getBooleanOr("IsPurging", false));
      this.setInPowerStruggle(input.getBooleanOr("IsInPowerStruggle", false));
      this.setSurvivorQueen(input.getBooleanOr("IsSurvivorQueen", false));
      this.setDownedQueen(input.getBooleanOr("IsDownedQueen", false));
      this.setMarkedForExecution(input.getBooleanOr("IsMarkedForExecution", false));
      this.setProfession(AbstractTribalEntity.KoboldProfession.fromString(input.getStringOr("Profession", "NONE")));
      String ownerStr = input.getStringOr("OwnerUUID", "");
      if (!ownerStr.isEmpty()) {
         try {
            this.setOwnerUUID(UUID.fromString(ownerStr));
         } catch (IllegalArgumentException var22) {
         }
      } else {
         this.setOwnerUUID(null);
      }

      this.setFoodLevel(input.getIntOr("FoodLevel", 20));
      this.setSaturationLevel(input.getFloatOr("Saturation", 5.0F));
      this.exhaustionLevel = input.getFloatOr("Exhaustion", 0.0F);
      this.eatCooldown = input.getIntOr("EatCooldown", 0);
      this.inventory.fromItemList(input.listOrEmpty("Inventory", ItemStack.CODEC));
      this.needsMorningWalk = input.getBooleanOr("NeedsMorningWalk", false);
      this.sleepCooldown = input.getIntOr("SleepCooldown", 0);
      this.inaugurationFestivalTicks = input.getIntOr("FestivalTicks", 0);
      int fcx = input.getIntOr("FestivalCenterX", Integer.MIN_VALUE);
      if (fcx != Integer.MIN_VALUE) {
         int fcy = input.getIntOr("FestivalCenterY", 0);
         int fcz = input.getIntOr("FestivalCenterZ", 0);
         this.inaugurationCenterPos = new BlockPos(fcx, fcy, fcz);
         this.inaugurationStructureName = input.getStringOr("FestivalStructName", "");
      }

      this.reprimandCooldown = input.getIntOr("ReprimandCooldown", 0);
      this.reprimandedCooldown = input.getIntOr("ReprimandedCooldown", 0);
      this.tribeWitnessedBaculo = input.getBooleanOr("WitnessedBaculo", false);
      if (this.tribeWitnessedBaculo && this.hasTribe()) {
         WITNESSED_BACULO_TRIBES.add(this.getTribeName());
      }

      this.baculoStareCooldown = input.getIntOr("BaculoStareCooldown", 0);
      if (input.getBooleanOr("HasAssignedArmorStand", false)) {
         String uuidStr = input.getStringOr("ArmorStandUUID", "");
         if (!uuidStr.isEmpty()) {
            try {
               UUID standUUID = UUID.fromString(uuidStr);
               this.assignedArmorStandUUID = standUUID;
               CLAIMED_ARMOR_STANDS.put(standUUID, this.getUUID());
            } catch (IllegalArgumentException var21) {
            }
         }
      }

      if (input.getBooleanOr("HasAssignedBed", false)) {
         int bx = input.getIntOr("BedX", 0);
         int by = input.getIntOr("BedY", 0);
         int bz = input.getIntOr("BedZ", 0);
         BlockPos bPos = new BlockPos(bx, by, bz);
         this.assignedBedPos = bPos;
         CLAIMED_BEDS.put(bPos, this.getUUID());
         this.setHomeTo(bPos, 100);
      }

      this.needsArmorRetrieval = input.getBooleanOr("NeedsArmorRetrieval", false);
      this.pacifistRouteChosen = input.getBooleanOr("PacifistRouteChosen", false);
      this.completedPacifistTrades = input.getIntOr("CompletedPacifistTrades", 0);
      this.pacifistOffers = (MerchantOffers)input.read("Offers", MerchantOffers.CODEC).orElse(null);
      this.setCommandStance(AbstractTribalEntity.CommandStance.fromString(input.getStringOr("CommandStance", "WORK")));
      this.setCustomGivenName(input.getStringOr("CustomGivenName", ""));
      this.setProfessionTier(input.getIntOr("ProfessionTier", 1));
      this.setProfessionXP(input.getIntOr("ProfessionXP", 0));
      this.setWeaponSpecialty(AbstractTribalEntity.WeaponSpecialty.fromOrdinal(input.getIntOr("WeaponSpecialty", 0)));
      this.lastTributeTime = input.getLongOr("LastTributeTime", 0L);
      this.lastGreetedDay = input.getLongOr("LastGreetedDay", -1L);
      if (input.getBooleanOr("HasGuardPos", false)) {
         int gx = input.getIntOr("GuardX", 0);
         int gy = input.getIntOr("GuardY", 0);
         int gz = input.getIntOr("GuardZ", 0);
         this.setGuardPosition(new BlockPos(gx, gy, gz));
      } else {
         this.setGuardPosition(null);
      }

      this.setProsperity(input.getIntOr("Prosperity", 0));
      this.designatedBuilderCount = input.getIntOr("DesignatedBuilderCount", 2);
      this.autonomousBuildingEnabled = input.getBooleanOr("AutonomousBuildingEnabled", false);
      this.canTillWildLand = input.getBooleanOr("CanTillWildLand", false);
      String savedMinerMode = input.getStringOr("MinerMiningMode", MinerMiningMode.STRUCTURED.name());

      try {
         this.minerMiningMode = MinerMiningMode.valueOf(savedMinerMode);
      } catch (Exception ignored) {
         this.minerMiningMode = MinerMiningMode.STRUCTURED;
      }

      String savedMinerTarget = input.getStringOr("MinerTargetResource", MinerTargetResource.ALL.name());

      try {
         this.minerTargetResource = MinerTargetResource.valueOf(savedMinerTarget);
      } catch (Exception ignored) {
         this.minerTargetResource = MinerTargetResource.ALL;
      }

      this.pendingExpeditionItems.clear();
      input.read("PendingExpeditionItems", ItemStack.CODEC.listOf()).ifPresent(list -> {
         for (ItemStack s : list) {
            if (s != null && !s.isEmpty()) {
               this.pendingExpeditionItems.add(s);
            }
         }
      });
      this.pendingExpeditionTarget = ScoutExpeditionTarget.byName(input.getStringOr("PendingExpeditionTarget", ""));
      this.pendingExpeditionDriedGhast = input.getBooleanOr("PendingExpeditionDriedGhast", false);
      this.entityData.set(DATA_HAS_EXPEDITION_REWARD, !this.pendingExpeditionItems.isEmpty());

      if (input.getBooleanOr("HasCreeperDirective", false)) {
         this.designatedAttackCreepers = input.getBooleanOr("DesignatedAttackCreepers", false);
      } else {
         this.designatedAttackCreepers = null;
      }

      if (input.getBooleanOr("HasEndermanDirective", false)) {
         this.designatedAttackEndermans = input.getBooleanOr("DesignatedAttackEndermans", false);
      } else {
         this.designatedAttackEndermans = null;
      }

      this.builtStructuresCount = input.getIntOr("BuiltStructuresCount", 0);
      this.builtTentsCount = input.getIntOr("BuiltTentsCount", 0);
      this.builtFarmsCount = input.getIntOr("BuiltFarmsCount", 0);
      this.builtStorehousesCount = input.getIntOr("BuiltStorehousesCount", 0);
      this.builtWatchtowersCount = input.getIntOr("BuiltWatchtowersCount", 0);
      int savedAngle = input.getIntOr("VillageOrientationAngle", -1);
      if (savedAngle >= 0) {
         this.villageOrientationAngle = savedAngle;
      }

      int plotCount = input.getIntOr("OccupiedPlotsCount", 0);
      this.occupiedVillagePlots.clear();

      for (int i = 0; i < plotCount; i++) {
         int minX = input.getIntOr("Plot_" + i + "_minX", 0);
         int minZ = input.getIntOr("Plot_" + i + "_minZ", 0);
         int maxX = input.getIntOr("Plot_" + i + "_maxX", 0);
         int maxZ = input.getIntOr("Plot_" + i + "_maxZ", 0);
         String typeName = input.getStringOr("Plot_" + i + "_type", "");
         NbtStructureLoader.StructureType plotType = null;
         if (!typeName.isEmpty()) {
            try {
               plotType = NbtStructureLoader.StructureType.valueOf(typeName);
            } catch (IllegalArgumentException var18) {
            }
         }

         this.occupiedVillagePlots.add(new NbtStructureLoader.VillagePlot(minX, minZ, maxX, maxZ, plotType));
      }

      if (this.builtStructuresCount > 0
         && this.builtTentsCount == 0
         && this.builtFarmsCount == 0
         && this.builtStorehousesCount == 0
         && this.builtWatchtowersCount == 0) {
         int deducedTents = 0;
         int deducedFarms = 0;
         int deducedStorehouses = 0;
         int deducedTowers = 0;

         for (NbtStructureLoader.VillagePlot plot : this.occupiedVillagePlots) {
            if (plot.structureType() != null) {
               switch (plot.structureType()) {
                  case TENT:
                     deducedTents++;
                     break;
                  case FARM:
                     deducedFarms++;
                     break;
                  case STOREHOUSE:
                     deducedStorehouses++;
                     break;
                  case WATCHTOWER:
                     deducedTowers++;
               }
            }
         }

         if (deducedTents + deducedFarms + deducedStorehouses + deducedTowers > 0) {
            this.builtTentsCount = deducedTents;
            this.builtFarmsCount = deducedFarms;
            this.builtStorehousesCount = deducedStorehouses;
            this.builtWatchtowersCount = deducedTowers;
         } else {
            if (this.builtStructuresCount >= 2) {
               this.builtTentsCount = Math.min(2, this.builtStructuresCount - 1);
            }

            if (this.builtStructuresCount >= 4) {
               this.builtFarmsCount = 1;
            }

            if (this.builtStructuresCount >= 5) {
               this.builtStorehousesCount = 1;
            }

            if (this.builtStructuresCount >= 6) {
               this.builtTentsCount = 3;
            }

            if (this.builtStructuresCount >= 7) {
               this.builtWatchtowersCount = 1;
            }

            if (this.builtStructuresCount >= 8) {
               this.builtFarmsCount = 2;
            }

            if (this.builtStructuresCount >= 9) {
               this.builtWatchtowersCount = 2;
            }
         }
      }

      if (input.getBooleanOr("HasCampCenter", false)) {
         int cx = input.getIntOr("CampCenterX", 0);
         int cy = input.getIntOr("CampCenterY", 0);
         int cz = input.getIntOr("CampCenterZ", 0);
         this.campCenterPos = new BlockPos(cx, cy, cz);
      } else {
         this.campCenterPos = null;
      }

      if (input.getBooleanOr("HasMiningZone", false)) {
         int mx = input.getIntOr("MiningZoneX", 0);
         int my = input.getIntOr("MiningZoneY", 0);
         int mz = input.getIntOr("MiningZoneZ", 0);
         this.miningZonePos = new BlockPos(mx, my, mz);
      } else {
         this.miningZonePos = null;
      }

      if (input.getBooleanOr("HasActiveProject", false)) {
         String typeName = input.getStringOr("ProjectType", "");
         if (!typeName.isEmpty()) {
            try {
               NbtStructureLoader.StructureType type = NbtStructureLoader.StructureType.valueOf(typeName);
               BlockPos origin = new BlockPos(input.getIntOr("ProjectOriginX", 0), input.getIntOr("ProjectOriginY", 0), input.getIntOr("ProjectOriginZ", 0));
               int varId = input.getIntOr("ProjectVariant", this.getTribeVariant());
               this.activeVillageProject = new VillageProject(type, origin, this.level(), KoboldTribeVariant.byId(varId));
               this.activeVillageProject.setTerraformed(input.getBooleanOr("ProjectTerraformed", false));
               int bIndex = input.getIntOr("ProjectBuildIndex", 0);

               for (int i = 0; i < bIndex && !this.activeVillageProject.isCompleted(); i++) {
                  this.activeVillageProject.advanceBuild();
               }
            } catch (IllegalArgumentException var23) {
            }
         }
      } else {
         this.activeVillageProject = null;
      }

      String avengeKillerStr = input.getStringOr("AvengeQueenKillerUUID", "");
      if (!avengeKillerStr.isEmpty()) {
         try {
            this.avengeQueenKillerUUID = UUID.fromString(avengeKillerStr);
         } catch (IllegalArgumentException var17) {
         }
      } else {
         this.avengeQueenKillerUUID = null;
      }

      this.powerStruggleDelayTicks = input.getIntOr("PowerStruggleDelayTicks", 0);
      String pendingTribe = input.getStringOr("PendingPowerStruggleTribe", "");
      this.pendingPowerStruggleTribe = pendingTribe.isEmpty() ? null : pendingTribe;
      if (input.getBooleanOr("HasPendingPowerStruggleCenter", false)) {
         double cx = input.getDoubleOr("PendingCenterX", 0.0);
         double cy = input.getDoubleOr("PendingCenterY", 0.0);
         double cz = input.getDoubleOr("PendingCenterZ", 0.0);
         this.pendingPowerStruggleCenter = new Vec3(cx, cy, cz);
      } else {
         this.pendingPowerStruggleCenter = null;
      }

      this.setReincarnating(input.getBooleanOr("IsReincarnating", false));
      this.reincarnationTicksRemaining = input.getIntOr("ReincarnationTicks", 0);
      this.pendingReincarnatedQueenRank = input.getStringOr("PendingReincarnatedQueenRank", "");
      this.pendingReincarnatedQueenName = input.getStringOr("PendingReincarnatedQueenName", "");
      String initStr = input.getStringOr("ReincarnationInitiatorUUID", "");
      if (!initStr.isEmpty()) {
         try {
            this.reincarnationInitiatorPlayerUUID = UUID.fromString(initStr);
         } catch (IllegalArgumentException var16) {
         }
      } else {
         this.reincarnationInitiatorPlayerUUID = null;
      }

      this.farmerSurplusTracker.clear();
      String surplusData = input.getStringOr("FarmerSurplusData", "");
      if (!surplusData.isEmpty()) {
         String[] entries = surplusData.split(";");
         for (String entryStr : entries) {
            String[] parts = entryStr.split(":");
            if (parts.length == 4) {
               Identifier rl = Identifier.tryParse(parts[0]);
               if (rl != null) {
                  BuiltInRegistries.ITEM.get(rl).ifPresent(ref -> {
                     Item it = ref.value();
                     if (it != Items.AIR) {
                        FarmerSurplusRecord rec = new FarmerSurplusRecord();
                        try {
                           rec.compostUsed = Integer.parseInt(parts[1]);
                           rec.feedUsed = Integer.parseInt(parts[2]);
                           rec.storeUsed = Integer.parseInt(parts[3]);
                           this.farmerSurplusTracker.put(it, rec);
                        } catch (NumberFormatException ignored) {}
                     }
                  });
               }
            }
         }
      }

      if (this.isOwned() || this.isAnyQueen() || this.hasCustomName()) {
         this.setPersistenceRequired();
      }
   }

   public enum ChestAction {
      RESTOCK_FOOD,
      RESTOCK_SEEDS,
      RESTOCK_ARROWS,
      RESTOCK_EQUIPMENT,
      STORE,
      ORGANIZE;
   }

   public enum ChestCategory {
      FOOD,
      SEEDS,
      TERRAIN,
      BUILDING,
      MINERALS,
      MEDICAL,
      MISC;
   }

   public static class ChestTask {
      public final BlockPos chestPos;
      public final AbstractTribalEntity.ChestCategory category;
      public final AbstractTribalEntity.ChestAction action;

      public ChestTask(BlockPos pos, AbstractTribalEntity.ChestCategory cat, AbstractTribalEntity.ChestAction action) {
         this.chestPos = pos;
         this.category = cat;
         this.action = action;
      }
   }

   public enum CommandStance {
      WORK("Rutina de Tribu", "\ud83c\udf3e"),
      FOLLOW("Siguiendo", "\ud83d\udeb6"),
      GUARD("En Guardia", "\ud83d\udee1");

      private final String displayName;
      private final String icon;

      CommandStance(String displayName, String icon) {
         this.displayName = displayName;
         this.icon = icon;
      }

      public String getTranslationKey() {
         return "stance.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT);
      }

      public MutableComponent getDisplayNameComponent() {
         return Component.translatable(this.getTranslationKey());
      }

      public String getDisplayName() {
         return this.displayName;
      }

      public String getIcon() {
         return this.icon;
      }

      public static AbstractTribalEntity.CommandStance fromString(String name) {
         if (name != null && !name.isEmpty()) {
            AbstractTribalEntity.CommandStance[] var4;
            int var3 = (var4 = values()).length;

            for (int var2 = 0; var2 < var3; var2++) {
               AbstractTribalEntity.CommandStance s = var4[var2];
               if (s.name().equalsIgnoreCase(name) || s.displayName.equalsIgnoreCase(name)) {
                  return s;
               }
            }

            return WORK;
         } else {
            return WORK;
         }
      }
   }

   public static class FoodTypeEntry {
      public final Item item;
      public int count;
      public final float saturationScore;

      public FoodTypeEntry(Item item, int count, float saturationScore) {
         this.item = item;
         this.count = count;
         this.saturationScore = saturationScore;
      }
   }

   public static class KoboldGroupData implements SpawnGroupData {
      public final boolean isQueenAssigned;
      public final String tribeName;
      public final int tribeVariant;

      public KoboldGroupData(boolean isQueenAssigned, String tribeName, int tribeVariant) {
         this.isQueenAssigned = isQueenAssigned;
         this.tribeName = tribeName;
         this.tribeVariant = tribeVariant;
      }

      public KoboldGroupData(boolean isQueenAssigned, String tribeName) {
         this(isQueenAssigned, tribeName, 0);
      }
   }

   public enum KoboldProfession {
      NONE("Súbdita"),
      FARMER("Granjera"),
      GUARD("Guardia"),
      VIGILANT("Vigilante"),
      HUNTER("Cazadora"),
      BUILDER("Constructora"),
      CARPENTER("Carpintera"),
      ALCHEMIST("Alquimista"),
      SCOUT("Exploradora"),
      MINER("Minera"),
      SORCERESS("Hechicera");

      private final String displayName;

      KoboldProfession(String displayName) {
         this.displayName = displayName;
      }

      public String getTranslationKey() {
         return "profession.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT);
      }

      public MutableComponent getDisplayNameComponent() {
         return Component.translatable(this.getTranslationKey());
      }

      public MutableComponent getPluralDisplayNameComponent() {
         return Component.translatable(this.getTranslationKey() + ".plural");
      }

      public String getDisplayName() {
         return this.displayName;
      }

      public static AbstractTribalEntity.KoboldProfession fromString(String name) {
         if (name != null && !name.isEmpty()) {
            AbstractTribalEntity.KoboldProfession[] var4;
            int var3 = (var4 = values()).length;

            for (int var2 = 0; var2 < var3; var2++) {
               AbstractTribalEntity.KoboldProfession p = var4[var2];
               if (p.name().equalsIgnoreCase(name) || p.displayName.equalsIgnoreCase(name)) {
                  return p;
               }
            }

            return NONE;
         } else {
            return NONE;
         }
      }

      public static AbstractTribalEntity.KoboldProfession getRandomProfession(RandomSource random) {
         AbstractTribalEntity.KoboldProfession[] professions = new AbstractTribalEntity.KoboldProfession[]{
            FARMER, GUARD, VIGILANT, HUNTER, BUILDER, CARPENTER, MINER, SCOUT, ALCHEMIST, SORCERESS
         };
         return professions[random.nextInt(professions.length)];
      }
   }

   public static class QueenDuel {
      public final AbstractTribalEntity queen1;
      public final LivingEntity queen2;

      public QueenDuel(AbstractTribalEntity queen1, LivingEntity queen2) {
         this.queen1 = queen1;
         this.queen2 = queen2;
      }

      public Vec3 getCenter() {
         Vec3 c1 = this.queen1.getDuelArenaCenter();
         if (c1 != null) {
            return c1;
         }

         LivingEntity var3 = this.queen2;
         if (this.queen2 instanceof AbstractTribalEntity) {
            AbstractTribalEntity q2 = (AbstractTribalEntity)var3;
            Vec3 c2 = q2.getDuelArenaCenter();
            if (c2 != null) {
               return c2;
            }
         }

         return this.queen1.position().add(this.queen2.position()).scale(0.5);
      }

      public boolean isActive() {
         if (this.queen1.isAlive() && this.queen2.isAlive()) {
            LivingEntity var2 = this.queen2;
            if (!(this.queen2 instanceof AbstractTribalEntity)) {
               LivingEntity var4 = this.queen2;
               if (this.queen2 instanceof Player) {
                  Player player = (Player)var4;
                  return this.queen1.isInPlayerDuelWith(player);
               } else {
                  return false;
               }
            } else {
               AbstractTribalEntity rivalQueen = (AbstractTribalEntity)var2;
               return this.queen1.isInQueenDuel() && rivalQueen.isInQueenDuel();
            }
         } else {
            return false;
         }
      }
   }

   public enum WeaponSpecialty {
      SWORD(0, "Espada", "Infantería Ligera", "Ataque rápido, barrido en área y bloqueo de escudo ágil."),
      AXE(1, "Hacha", "Vanguardia Rompe-Escudos", "Daño contundente masivo (+20%) y rotura forzada de escudos enemigos."),
      SPEAR(2, "Lanza", "Falange Centinela", "Rango extendido de 3.8m y retroceso táctico evasivo anti-creeper."),
      MACE(3, "Mazo", "Martillo Sísmico", "Salto aéreo propulsado y smash attack con onda expansiva de 3.5m."),
      TRIDENT(4, "Tridente", "Empaladora Marina", "Ignora el 30% de armadura. Afinidad marina y bonificador en lluvia.");

      private final int id;
      private final String displayName;
      private final String roleTitle;
      private final String description;

      WeaponSpecialty(int id, String displayName, String roleTitle, String description) {
         this.id = id;
         this.displayName = displayName;
         this.roleTitle = roleTitle;
         this.description = description;
      }

      public int getId() {
         return this.id;
      }

      public String getDisplayNameKey() {
         return "weapon_specialty.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT) + ".name";
      }

      public String getRoleTitleKey() {
         return "weapon_specialty.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT) + ".role";
      }

      public String getDescriptionKey() {
         return "weapon_specialty.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT) + ".desc";
      }

      public MutableComponent getDisplayNameComponent() {
         return Component.translatable(this.getDisplayNameKey());
      }

      public MutableComponent getRoleTitleComponent() {
         return Component.translatable(this.getRoleTitleKey());
      }

      public MutableComponent getDescriptionComponent() {
         return Component.translatable(this.getDescriptionKey());
      }

      public String getDisplayName() {
         return this.displayName;
      }

      public String getRoleTitle() {
         return this.roleTitle;
      }

      public String getDescription() {
         return this.description;
      }

      public static AbstractTribalEntity.WeaponSpecialty fromOrdinal(int ordinal) {
         return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : SWORD;
      }
   }
}
