package com.mystrixstudio.doorsthehunt.persistence;

import com.mystrixstudio.doorsthehunt.door.DoorRecord;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.PersistentState;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class DoorRegistryState extends PersistentState {
    public static final String SAVE_KEY = "doors_the_hunt";
    public static final Type<DoorRegistryState> TYPE = new Type<>(DoorRegistryState::new, DoorRegistryState::fromNbt, null);

    private final Map<String, DoorRecord> doors = new LinkedHashMap<>();
    private final Map<String, Set<String>> groups = new LinkedHashMap<>();

    public Map<String, DoorRecord> doors() { return doors; }
    public Map<String, Set<String>> groups() { return groups; }
    public Collection<DoorRecord> values() { return doors.values(); }

    public static DoorRegistryState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        DoorRegistryState state = new DoorRegistryState();
        NbtList doorList = nbt.getList("doors", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < doorList.size(); i++) {
            DoorRecord record = DoorRecord.fromNbt(doorList.getCompound(i));
            if (!record.id().isBlank()) state.doors.put(record.id(), record);
        }

        NbtList groupList = nbt.getList("groups", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < groupList.size(); i++) {
            NbtCompound group = groupList.getCompound(i);
            String id = group.getString("id");
            if (id.isBlank()) continue;
            LinkedHashSet<String> members = new LinkedHashSet<>();
            NbtList memberList = group.getList("members", NbtElement.STRING_TYPE);
            for (int m = 0; m < memberList.size(); m++) members.add(memberList.getString(m));
            state.groups.put(id, members);
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList doorList = new NbtList();
        for (DoorRecord record : doors.values()) doorList.add(record.toNbt());
        nbt.put("doors", doorList);

        NbtList groupList = new NbtList();
        for (Map.Entry<String, Set<String>> entry : groups.entrySet()) {
            NbtCompound group = new NbtCompound();
            group.putString("id", entry.getKey());
            NbtList members = new NbtList();
            for (String member : entry.getValue()) members.add(NbtString.of(member));
            group.put("members", members);
            groupList.add(group);
        }
        nbt.put("groups", groupList);
        return nbt;
    }
}
