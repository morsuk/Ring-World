package net.morsuk.ringworld;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;

final class PackConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PRESET = "data/ringworld/worldgen/world_preset/ring.json";

    private PackConfig() {}

    private static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve(RingWorld.MOD_ID);
    }

    static void writeDefaults() {
        try {
            Path preset = root().resolve(PRESET);
            if (Files.notExists(preset)) {
                Files.createDirectories(preset.getParent());
                try (InputStream in = PackConfig.class.getResourceAsStream("/" + PRESET)) {
                    if (in == null) throw new IOException("Default preset missing from the mod jar");
                    Files.copy(in, preset);
                }
            }
            Path meta = root().resolve("pack.mcmeta");
            if (Files.notExists(meta)) {
                Files.writeString(meta,
                        "{\"pack\":{\"pack_format\":48,\"description\":\"Ring World config\"}}",
                        StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            LOGGER.error("Could not write the Ring World config; the built-in preset will be used", e);
        }
    }

    static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || Files.notExists(root().resolve("pack.mcmeta"))) return;

        event.addRepositorySource(consumer -> {
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo("ringworld_config", Component.literal("Ring World config"),
                            PackSource.BUILT_IN, Optional.empty()),
                    new PathPackResources.PathResourcesSupplier(root()),
                    PackType.SERVER_DATA,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack != null) consumer.accept(pack);
        });
    }
}
