package org.kingpixel.cobblemonpatches.cache;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Immutable thread-safe cache snapshots for {@link SpawningCondition}.
 */
public final class SpawningConditionCache {

  private SpawningConditionCache() {
  }

  public static final class BiomeSnapshot {
    public final Set<RegistryLikeCondition<Biome>> source;
    public final RegistryLikeCondition<Biome>[] array;

    public BiomeSnapshot(
        Set<RegistryLikeCondition<Biome>> source,
        RegistryLikeCondition<Biome>[] array
    ) {
      this.source = source;
      this.array = array;
    }
  }

  public static final class StructureSnapshot {
    public final List<Either<ResourceLocation, TagKey<Structure>>> source;
    public final Object[] rawEntries;
    public final ResourceLocation[] ids;
    public final TagKey<Structure>[] tags;

    public StructureSnapshot(
        List<Either<ResourceLocation, TagKey<Structure>>> source,
        Object[] rawEntries,
        ResourceLocation[] ids,
        TagKey<Structure>[] tags
    ) {
      this.source = source;
      this.rawEntries = rawEntries;
      this.ids = ids;
      this.tags = tags;
    }

    public boolean matches(List<Either<ResourceLocation, TagKey<Structure>>> list) {
      if (this.source != list) {
        return false;
      }
      int size = list.size();
      if (this.rawEntries.length != size) {
        return false;
      }
      for (int i = 0; i < size; i++) {
        if (this.rawEntries[i] != list.get(i)) {
          return false;
        }
      }
      return true;
    }
  }
}
