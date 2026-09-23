package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.Optional;

public final class DoorTextureDiagnostics {
    private static final Identifier BASE_TEXTURE =
            DoorsTheHunt.id("textures/block/puertilla.png");
    private static final Identifier GLOW_TEXTURE =
            DoorsTheHunt.id("textures/block/puertilla_glowing.png");

    private DoorTextureDiagnostics() {}

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(DoorTextureDiagnostics::validate);
    }

    private static void validate(MinecraftClient client) {
        validateTexture(client, BASE_TEXTURE, "base");
        validateTexture(client, GLOW_TEXTURE, "glow");
    }

    private static void validateTexture(MinecraftClient client, Identifier id, String label) {
        try {
            Optional<Resource> resource = client.getResourceManager().getResource(id);
            if (resource.isEmpty()) {
                DoorsTheHunt.LOGGER.error(
                        "Door {} texture is missing from the active client resources: {}",
                        label,
                        id
                );
                return;
            }

            try (InputStream raw = resource.get().getInputStream();
                 DataInputStream input = new DataInputStream(raw)) {
                byte[] signature = new byte[8];
                input.readFully(signature);

                boolean png = (signature[0] & 0xff) == 0x89
                        && signature[1] == 0x50
                        && signature[2] == 0x4e
                        && signature[3] == 0x47
                        && signature[4] == 0x0d
                        && signature[5] == 0x0a
                        && signature[6] == 0x1a
                        && signature[7] == 0x0a;

                if (!png) {
                    DoorsTheHunt.LOGGER.error("Door {} texture is not a valid PNG: {}", label, id);
                    return;
                }

                int ihdrLength = input.readInt();
                int ihdrType = input.readInt();
                if (ihdrLength != 13 || ihdrType != 0x49484452) {
                    DoorsTheHunt.LOGGER.error("Door {} texture has an invalid IHDR: {}", label, id);
                    return;
                }

                int width = input.readInt();
                int height = input.readInt();

                if (width != 512 || height != 512) {
                    DoorsTheHunt.LOGGER.error(
                            "Door {} texture has wrong dimensions: {} is {}x{} (expected 512x512)",
                            label,
                            id,
                            width,
                            height
                    );
                    return;
                }

                DoorsTheHunt.LOGGER.info(
                        "Door {} texture validated: {} ({}x{})",
                        label,
                        id,
                        width,
                        height
                );
            }
        } catch (Exception exception) {
            DoorsTheHunt.LOGGER.error("Failed to validate door {} texture {}", label, id, exception);
        }
    }
}
