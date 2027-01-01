package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.MoonPhaseRange;
import com.cobblemon.mod.common.api.spawning.TimeRange;
import com.cobblemon.mod.common.api.spawning.condition.AppendageCondition;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import com.cobblemon.mod.common.block.entity.PokeSnackBlockEntity;
import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.kingpixel.cobblemonpatches.spawning.FastSpawningCondition;
import org.kingpixel.cobblemonpatches.cache.SpawningConditionCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Eliminates CallbackInfoReturnable boxing, LinkedHashMap iterator allocations, ArrayList
 * iterators, and Either.left() Optional allocations inside SpawningCondition.fits().
 */
@Mixin(value = SpawningCondition.class, remap = false)
public abstract class SpawningConditionMixin implements FastSpawningCondition {

  @Unique
  private static final ResourceLocation[] cobblemonPatches$EMPTY_RESOURCE_LOCATIONS = new ResourceLocation[0];

  @Unique
  private static final TagKey<?>[] cobblemonPatches$EMPTY_STRUCTURE_TAGS = new TagKey<?>[0];

  @Shadow private List<ResourceLocation> dimensions;
  @Shadow private Set<RegistryLikeCondition<Biome>> biomes;
  @Shadow private MoonPhaseRange moonPhase;
  @Shadow private Boolean canSeeSky;
  @Shadow private Float minX;
  @Shadow private Float minY;
  @Shadow private Float minZ;
  @Shadow private Float maxX;
  @Shadow private Float maxY;
  @Shadow private Float maxZ;
  @Shadow private Integer minLight;
  @Shadow private Integer maxLight;
  @Shadow private Integer minSkyLight;
  @Shadow private Integer maxSkyLight;
  @Shadow private Boolean isRaining;
  @Shadow private Boolean isThundering;
  @Shadow private TimeRange timeRange;
  @Shadow private List<Either<ResourceLocation, TagKey<Structure>>> structures;
  @Shadow private Boolean isSlimeChunk;
  @Shadow private List<String> markers;
  @Shadow private Boolean isPokeSnack;
  @Shadow private List<AppendageCondition> appendages;

  @Unique
  private volatile SpawningConditionCache.BiomeSnapshot cobblemonPatches$biomeSnapshot;

  @Unique
  private volatile SpawningConditionCache.StructureSnapshot cobblemonPatches$structureSnapshot;

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for SpawningCondition.fits() avoiding CallbackInfoReturnable,
   *         Boolean boxing, iterators, and Either.left() Optional allocations on the spawning hot path.
   */
  @Overwrite
  protected boolean fits(SpawnablePosition spawnablePosition) {
    return cobblemonPatches$baseFits(spawnablePosition);
  }

  @Override
  public boolean cobblemonPatches$baseFits(SpawnablePosition spawnablePosition) {
    if (this.isPokeSnack != null
        && (spawnablePosition.getSpawner() instanceof PokeSnackBlockEntity.Spawner) != this.isPokeSnack) {
      return false;
    }

    BlockPos pos = spawnablePosition.getPosition();
    if (!cobblemonPatches$fitsCoordinates(pos)) {
      return false;
    }

    if (this.moonPhase != null && !this.moonPhase.contains(spawnablePosition.getMoonPhase())) {
      return false;
    }

    if (!cobblemonPatches$fitsLightAndEnvironment(spawnablePosition)) {
      return false;
    }

    if (!cobblemonPatches$fitsDimensionsAndMarkers(spawnablePosition)) {
      return false;
    }

    if (!cobblemonPatches$fitsBiomes(spawnablePosition)) {
      return false;
    }

    if (!cobblemonPatches$fitsAppendages(spawnablePosition)) {
      return false;
    }

    if (!cobblemonPatches$fitsStructures(spawnablePosition, pos)) {
      return false;
    }

    if (Boolean.TRUE.equals(this.isSlimeChunk)) {
      ServerLevel world = spawnablePosition.getWorld();
      boolean slime = WorldgenRandom.seedSlimeChunk(pos.getX() >> 4, pos.getZ() >> 4, world.getSeed(), 987234911L)
          .nextInt(10) == 0;
      if (!slime) {
        return false;
      }
    }

    return true;
  }

  @Unique
  private boolean cobblemonPatches$fitsCoordinates(BlockPos pos) {
    float x = pos.getX();
    if ((this.minX != null && x < this.minX) || (this.maxX != null && x > this.maxX)) {
      return false;
    }
    float y = pos.getY();
    if ((this.minY != null && y < this.minY) || (this.maxY != null && y > this.maxY)) {
      return false;
    }
    float z = pos.getZ();
    return (this.minZ == null || z >= this.minZ) && (this.maxZ == null || z <= this.maxZ);
  }

  @Unique
  private boolean cobblemonPatches$fitsLightAndEnvironment(SpawnablePosition spawnablePosition) {
    if (this.minLight != null || this.maxLight != null) {
      int light = spawnablePosition.getLight();
      if ((this.maxLight != null && light > this.maxLight) || (this.minLight != null && light < this.minLight)) {
        return false;
      }
    }

    if (this.minSkyLight != null || this.maxSkyLight != null) {
      int skyLight = spawnablePosition.getSkyLight();
      if ((this.maxSkyLight != null && skyLight > this.maxSkyLight)
          || (this.minSkyLight != null && skyLight < this.minSkyLight)) {
        return false;
      }
    }

    if (this.timeRange != null) {
      int dayTime = (int) (spawnablePosition.getWorld().getDayTime() % 24000L);
      if (!this.timeRange.contains(dayTime)) {
        return false;
      }
    }

    if (this.canSeeSky != null && spawnablePosition.getCanSeeSky() != this.canSeeSky) {
      return false;
    }

    if (this.isRaining != null && spawnablePosition.getWorld().isRaining() != this.isRaining) {
      return false;
    }

    return this.isThundering == null || spawnablePosition.getWorld().isThundering() == this.isThundering;
  }

  @Unique
  private boolean cobblemonPatches$fitsDimensionsAndMarkers(SpawnablePosition spawnablePosition) {
    List<ResourceLocation> dims = this.dimensions;
    if (dims != null && !dims.isEmpty()) {
      ResourceLocation dimLocation = spawnablePosition.getWorld().dimension().location();
      boolean matched = false;
      for (int i = 0; i < dims.size(); i++) {
        if (dimLocation.equals(dims.get(i))) {
          matched = true;
          break;
        }
      }
      if (!matched) {
        return false;
      }
    }

    List<String> reqMarkers = this.markers;
    if (reqMarkers != null && !reqMarkers.isEmpty()) {
      Set<String> posMarkers = spawnablePosition.getMarkers();
      if (posMarkers.isEmpty()) {
        return false;
      }
      boolean matched = false;
      for (int i = 0; i < reqMarkers.size(); i++) {
        if (posMarkers.contains(reqMarkers.get(i))) {
          matched = true;
          break;
        }
      }
      if (!matched) {
        return false;
      }
    }

    return true;
  }

  @Unique
  @SuppressWarnings("unchecked")
  private boolean cobblemonPatches$fitsBiomes(SpawnablePosition spawnablePosition) {
    Set<RegistryLikeCondition<Biome>> biomeSet = this.biomes;
    if (biomeSet == null || biomeSet.isEmpty()) {
      return true;
    }

    SpawningConditionCache.BiomeSnapshot snapshot = this.cobblemonPatches$biomeSnapshot;
    RegistryLikeCondition<Biome>[] biomeArray;
    if (snapshot != null && snapshot.source == biomeSet && snapshot.array.length == biomeSet.size()) {
      biomeArray = snapshot.array;
    } else {
      biomeArray = biomeSet.toArray(new RegistryLikeCondition[0]);
      this.cobblemonPatches$biomeSnapshot = new SpawningConditionCache.BiomeSnapshot(biomeSet, biomeArray);
    }

    Holder<Biome> biomeHolder = spawnablePosition.getBiomeHolder();
    for (int i = 0; i < biomeArray.length; i++) {
      if (biomeArray[i].fits(biomeHolder)) {
        return true;
      }
    }
    return false;
  }

  @Unique
  private boolean cobblemonPatches$fitsAppendages(SpawnablePosition spawnablePosition) {
    List<AppendageCondition> list = this.appendages;
    for (int i = 0; i < list.size(); i++) {
      if (!list.get(i).fits(spawnablePosition)) {
        return false;
      }
    }
    return true;
  }

  @Unique
  private boolean cobblemonPatches$fitsStructures(SpawnablePosition spawnablePosition, BlockPos pos) {
    List<Either<ResourceLocation, TagKey<Structure>>> list = this.structures;
    if (list == null || list.isEmpty()) {
      return true;
    }

    SpawningConditionCache.StructureSnapshot snapshot = this.cobblemonPatches$structureSnapshot;
    if (snapshot == null || !snapshot.matches(list)) {
      snapshot = cobblemonPatches$buildStructureSnapshot(list);
      this.cobblemonPatches$structureSnapshot = snapshot;
    }

    StructureManager structureManager = spawnablePosition.getWorld().structureManager();
    SpawnablePosition.StructureChunkCache structureCache = spawnablePosition.getStructureCache(pos);

    ResourceLocation[] ids = snapshot.ids;
    for (int i = 0; i < ids.length; i++) {
      if (structureCache.check(structureManager, pos, ids[i])) {
        return true;
      }
    }

    TagKey<Structure>[] tags = snapshot.tags;
    for (int i = 0; i < tags.length; i++) {
      if (structureCache.check(structureManager, pos, tags[i])) {
        return true;
      }
    }

    return false;
  }

  @Unique
  @SuppressWarnings("unchecked")
  private static SpawningConditionCache.StructureSnapshot cobblemonPatches$buildStructureSnapshot(
      List<Either<ResourceLocation, TagKey<Structure>>> list
  ) {
    int size = list.size();
    Object[] rawEntries = new Object[size];
    int idCount = 0;
    int tagCount = 0;
    for (int i = 0; i < size; i++) {
      Either<ResourceLocation, TagKey<Structure>> entry = list.get(i);
      rawEntries[i] = entry;
      if (entry.left().isPresent()) {
        idCount++;
      } else {
        tagCount++;
      }
    }

    ResourceLocation[] ids = idCount == 0
        ? cobblemonPatches$EMPTY_RESOURCE_LOCATIONS
        : new ResourceLocation[idCount];
    TagKey<Structure>[] tags = tagCount == 0
        ? (TagKey<Structure>[]) cobblemonPatches$EMPTY_STRUCTURE_TAGS
        : (TagKey<Structure>[]) new TagKey<?>[tagCount];

    int idIdx = 0;
    int tagIdx = 0;
    for (int i = 0; i < size; i++) {
      Either<ResourceLocation, TagKey<Structure>> entry = (Either<ResourceLocation, TagKey<Structure>>) rawEntries[i];
      Optional<ResourceLocation> left = entry.left();
      if (left.isPresent()) {
        ids[idIdx++] = left.get();
      } else {
        tags[tagIdx++] = entry.right().orElseThrow();
      }
    }

    return new SpawningConditionCache.StructureSnapshot(list, rawEntries, ids, tags);
  }
}
