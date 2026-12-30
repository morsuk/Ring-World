package net.morsuk.ringworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RingWorld.MOD_ID)
public final class RingWorld {
    public static final String MOD_ID = "ringworld";

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MOD_ID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, MOD_ID);

    static {
        GENERATORS.register("ring", () -> RingChunkGenerator.CODEC);
        BIOME_SOURCES.register("ring", () -> RingBiomeSource.CODEC);
    }

    public RingWorld(IEventBus modBus) {
        GENERATORS.register(modBus);
        BIOME_SOURCES.register(modBus);
        PackConfig.writeDefaults();
        modBus.addListener(PackConfig::addPack);
    }
}
