package net.morsuk.ringworld;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;


public record Ring(ResourceLocation biome, int thickness, Optional<ResourceLocation> fallbackBiome, int surfaceY, Block top, Block under, Block filler, Block fluid, int fluidDepth) {

    private static final Codec<Block> BLOCK = BuiltInRegistries.BLOCK.byNameCodec();

    public static final Codec<Ring> CODEC = RecordCodecBuilder.create(ringInstance -> ringInstance.group(
            ResourceLocation.CODEC.fieldOf("biome").forGetter(Ring::biome),
            Codec.intRange(0, 30_000_000).optionalFieldOf("thickness", 0).forGetter(Ring::thickness),
            ResourceLocation.CODEC.optionalFieldOf("fallback_biome").forGetter(Ring::fallbackBiome),
            Codec.intRange(-59, 255).optionalFieldOf("surface_y", 63).forGetter(Ring::surfaceY),
            BLOCK.optionalFieldOf("top", Blocks.GRASS_BLOCK).forGetter(Ring::top),
            BLOCK.optionalFieldOf("under", Blocks.DIRT).forGetter(Ring::under),
            BLOCK.optionalFieldOf("filler", Blocks.STONE).forGetter(Ring::filler),
            BLOCK.optionalFieldOf("fluid", Blocks.WATER).forGetter(Ring::fluid),
            Codec.intRange(0, 64).optionalFieldOf("fluid_depth", 0).forGetter(Ring::fluidDepth)
    ).apply(ringInstance, Ring::new));


    public ResourceLocation effectiveBiome() {
        String namespace = biome.getNamespace();
        boolean missing = !namespace.equals("minecraft") && !ModList.get().isLoaded(namespace);
        return missing ? fallbackBiome.orElse(biome) : biome;
    }
}
