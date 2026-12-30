package net.morsuk.ringworld;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;

public final class RingChunkGenerator extends ChunkGenerator {
    private static final int MIN_Y = -64;
    private static final int DEPTH = 384;

    private final RingBiomeSource rings;

    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(RingWorld.MOD_ID, "ores"));

    public static final MapCodec<RingChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(generatorInstance -> generatorInstance.group(
            RingBiomeSource.CODEC.forGetter(generator -> generator.rings),
            Codec.BOOL.optionalFieldOf("ores", true).forGetter(generator -> generator.ores)
    ).apply(generatorInstance, RingChunkGenerator::new));

    private final boolean ores;

    public RingChunkGenerator(RingBiomeSource rings, boolean ores) {
        super(rings, generationSettings(ores));
        this.rings = rings;
        this.ores = ores;
    }

    private static Function<Holder<Biome>, BiomeGenerationSettings> generationSettings(boolean ores) {
        if (ores) return biome -> biome.value().getGenerationSettings();
        return Util.memoize(RingChunkGenerator::withoutOres);
    }

    private static BiomeGenerationSettings withoutOres(Holder<Biome> biome) {
        BiomeGenerationSettings.PlainBuilder builder = new BiomeGenerationSettings.PlainBuilder();
        List<HolderSet<PlacedFeature>> steps = biome.value().getGenerationSettings().features();
        for (int step = 0; step < steps.size(); step++) {
            for (Holder<PlacedFeature> feature : steps.get(step)) {
                if (!isOre(feature.value())) builder.addFeature(step, feature);
            }
        }
        return builder.build();
    }

    private static boolean isOre(PlacedFeature placed) {
        return placed.getFeatures().anyMatch(configured ->
                configured.config() instanceof OreConfiguration config && config.targetStates.stream().anyMatch(target -> target.state.is(ORES)));
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    private static BlockState stateAt(Ring ring, int y) {
        int ground = Math.max(MIN_Y + 1, ring.surfaceY() - ring.fluidDepth());
        if (y > ring.surfaceY()) return Blocks.AIR.defaultBlockState();
        if (y > ground) return ring.fluid().defaultBlockState();
        if (y == MIN_Y) return Blocks.BEDROCK.defaultBlockState();
        if (y == ground) return ring.top().defaultBlockState();
        if (y >= ground - 3) return ring.under().defaultBlockState();
        return ring.filler().defaultBlockState();
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ChunkPos chunkPos = chunk.getPos();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                Ring ring = rings.ringAt(chunkPos.getMinBlockX() + x, chunkPos.getMinBlockZ() + z);
                for (int y = MIN_Y; y <= ring.surfaceY(); y++) {
                    BlockState state = stateAt(ring, y);
                    chunk.setBlockState(pos.set(x, y, z), state, false);
                    oceanFloor.update(x, y, z, state);
                    worldSurface.update(x, y, z, state);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        Ring ring = rings.ringAt(x, z);
        for (int y = ring.surfaceY(); y >= MIN_Y; y--) {
            if (type.isOpaque().test(stateAt(ring, y))) return y + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        Ring ring = rings.ringAt(x, z);
        BlockState[] column = new BlockState[level.getHeight()];
        for (int i = 0; i < column.length; i++) {
            column[i] = stateAt(ring, level.getMinBuildHeight() + i);
        }
        return new NoiseColumn(level.getMinBuildHeight(), column);
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos chunkPos = region.getCenter();
        Holder<Biome> biome = region.getBiome(chunkPos.getWorldPosition().atY(region.getMaxBuildHeight() - 1));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, biome, chunkPos, random);
    }

    @Override
    public int getSpawnHeight(LevelHeightAccessor level) {
        return rings.ringAt(0, 0).surfaceY() + 1;
    }

    @Override
    public int getSeaLevel() {
        return 63;
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    @Override
    public int getGenDepth() {
        return DEPTH;
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Ring biome: " + rings.ringAt(pos.getX(), pos.getZ()).effectiveBiome() + " r=" + (int) Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ()));
    }
}
