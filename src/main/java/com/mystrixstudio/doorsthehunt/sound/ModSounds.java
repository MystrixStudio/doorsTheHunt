package com.mystrixstudio.doorsthehunt.sound;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
    public static final SoundEvent DOOR_OPEN = register("door_open");
    public static final SoundEvent DOOR_CLOSE = register("door_close");

    private ModSounds() {}

    private static SoundEvent register(String path) {
        Identifier id = DoorsTheHunt.id(path);

        // Fixed audible range requested for the hangar doors.
        return Registry.register(
                Registries.SOUND_EVENT,
                id,
                SoundEvent.of(id, 64.0F)
        );
    }

    public static void register() {
        // Class loading performs registration.
    }
}
