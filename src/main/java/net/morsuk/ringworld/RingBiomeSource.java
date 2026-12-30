package net.morsuk.ringworld;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

public final class RingBiomeSource extends BiomeSource {
    private static final Codec<RingMath.Beyond> BEYOND = Codec.STRING.comapFlatMap(str -> {
        for (RingMath.Beyond beyond : RingMath.Beyond.values()) {
            if (beyond.name().equalsIgnoreCase(str)) return DataResult.success(beyond);
        }
        return DataResult.error(() -> "Unknown 'beyond' mode: " + str);
    }, beyond -> beyond.name().toLowerCase(Locale.ROOT));

    public static final MapCodec<RingBiomeSource> CODEC = RecordCodecBuilder.<RingBiomeSource>mapCodec(sourceInstance -> sourceInstance.group(
            Ring.CODEC.listOf().fieldOf("rings").forGetter(source -> source.rings),
            BEYOND.optionalFieldOf("beyond", RingMath.Beyond.CLAMP).forGetter(source -> source.beyond),
            Codec.INT.optionalFieldOf("repeat_from", 0).forGetter(source -> source.repeatFrom),
            Ring.CODEC.optionalFieldOf("fallback_ring").forGetter(source -> source.fallback),
            RegistryOps.retrieveGetter(Registries.BIOME)
    ).apply(sourceInstance, RingBiomeSource::new)).validate(RingBiomeSource::check);

    private final List<Ring> rings;
    private final RingMath.Beyond beyond;
    private final int repeatFrom;
    private final Optional<Ring> fallback;
    private final int[] thickness;
    private final List<Holder<Biome>> biomes;
    private final Holder<Biome> fallbackHolder;

    private RingBiomeSource(List<Ring> rings, RingMath.Beyond beyond, int repeatFrom, Optional<Ring> fallback, HolderGetter<Biome> lookup) {
        this.rings = rings;
        this.beyond = beyond;
        this.repeatFrom = repeatFrom;
        this.fallback = fallback;
        this.thickness = rings.stream().mapToInt(Ring::thickness).toArray();
        this.biomes = rings.stream().map(ring -> resolve(lookup, ring)).toList();
        this.fallbackHolder = fallback.map(ring -> resolve(lookup, ring)).orElse(null);
    }

    private static Holder<Biome> resolve(HolderGetter<Biome> lookup, Ring ring) {
        return lookup.getOrThrow(ResourceKey.create(Registries.BIOME, ring.effectiveBiome()));
    }

    private static DataResult<RingBiomeSource> check(RingBiomeSource biomeSource) {
        if (biomeSource.rings.isEmpty()) return DataResult.error(() -> "'rings' must not be empty");
        if (biomeSource.rings.stream().anyMatch(ring -> ring.thickness() <= 0))
            return DataResult.error(() -> "Every ring needs a thickness above 0");
        if (biomeSource.repeatFrom < 0 || biomeSource.repeatFrom >= biomeSource.rings.size())
            return DataResult.error(() -> "'repeat_from' is out of range");
        if (biomeSource.beyond == RingMath.Beyond.FALLBACK && biomeSource.fallback.isEmpty())
            return DataResult.error(() -> "beyond=fallback needs 'fallback_ring'");
        return DataResult.success(biomeSource);
    }

    private int indexAt(int blockX, int blockZ) {
        double x = (blockX & ~3) + 2;
        double z = (blockZ & ~3) + 2;
        return RingMath.indexAt(Math.sqrt(x * x + z * z), thickness, beyond, repeatFrom);
    }

    public Ring ringAt(int blockX, int blockZ) {
        int i = indexAt(blockX, blockZ);
        return i < 0 ? fallback.orElseThrow() : rings.get(i);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int i = indexAt(QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ));
        return i < 0 ? fallbackHolder : biomes.get(i);
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        Stream<Holder<Biome>> ringBiomes = biomes.stream();
        if (beyond == RingMath.Beyond.FALLBACK) {
            ringBiomes = Stream.concat(ringBiomes, Stream.of(fallbackHolder));
        }
        return ringBiomes.distinct();
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
