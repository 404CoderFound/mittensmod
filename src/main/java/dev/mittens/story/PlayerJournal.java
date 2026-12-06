package dev.mittens.story;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerJournal extends PersistentState {
    private static final Type<PlayerJournal> TYPE = new Type<>(PlayerJournal::new, PlayerJournal::read, null);
    private final Map<UUID, Memory> players = new HashMap<>();

    public static PlayerJournal get(ServerPlayerEntity player) {
        return player.getServer().getOverworld().getPersistentStateManager().getOrCreate(TYPE, "mittens_journal");
    }

    Memory memory(ServerPlayerEntity player) {
        return players.computeIfAbsent(player.getUuid(), ignored -> new Memory());
    }

    static PlayerJournal read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        PlayerJournal state = new PlayerJournal();
        for (NbtElement entry : nbt.getList("players", NbtElement.COMPOUND_TYPE)) {
            if (entry instanceof NbtCompound player && player.containsUuid("id")) {
                state.players.put(player.getUuid("id"), Memory.read(player));
            }
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList entries = new NbtList();
        players.forEach((id, memory) -> {
            NbtCompound player = memory.write();
            player.putUuid("id", id);
            entries.add(player);
        });
        nbt.putInt("version", 1);
        nbt.put("players", entries);
        return nbt;
    }

    static final class Memory {
        int phase = 1;
        int trust;
        int encounters;
        int matches;
        int activeSamples;
        boolean clue;
        String ending = "";
        private BlockPos lastSample;
        private String lastDimension = "";
        private final List<Site> sites = new ArrayList<>();

        void observe(String dimension, BlockPos position) {
            if (dimension.equals(lastDimension) && lastSample != null && lastSample.isWithinDistance(position, 12)) {
                return;
            }
            activeSamples = Math.min(1_000_000, activeSamples + 1);
            lastDimension = dimension;
            lastSample = position.toImmutable();
            for (int index = 0; index < sites.size(); index++) {
                Site site = sites.get(index);
                if (site.dimension.equals(dimension) && site.position.isWithinDistance(position, 7)) {
                    sites.set(index, new Site(dimension, site.position, Math.min(500, site.visits + 1)));
                    return;
                }
            }
            if (sites.size() >= 24) {
                Site weakest = sites.stream().min(Comparator.comparingInt(Site::visits)).orElseThrow();
                sites.remove(weakest);
            }
            sites.add(new Site(dimension, position.toImmutable(), 1));
        }

        BlockPos familiarSite(String dimension, BlockPos near) {
            return sites.stream().filter(site -> site.visits >= 3 && site.dimension.equals(dimension)
                            && site.position.isWithinDistance(near, 32) && !site.position.isWithinDistance(near, 7))
                    .max(Comparator.comparingInt(Site::visits)).map(Site::position).orElse(null);
        }

        boolean knowsRoute() {
            return sites.stream().anyMatch(site -> site.visits >= 3);
        }

        void advance() {
            if (phase == 1 && (encounters >= 2 || trust >= 1)) phase = 2;
            if (phase == 2 && (knowsRoute() || matches >= 1)) phase = 3;
            if (phase == 3 && encounters >= 4) phase = 4;
            if (phase == 4 && (matches >= 1 || clue) && encounters >= 5) phase = 5;
            if (phase == 5 && clue && (matches >= 2 || trust >= 3)) phase = 6;
        }

        private NbtCompound write() {
            NbtCompound nbt = new NbtCompound();
            nbt.putInt("phase", phase);
            nbt.putInt("trust", trust);
            nbt.putInt("encounters", encounters);
            nbt.putInt("matches", matches);
            nbt.putInt("active_samples", activeSamples);
            nbt.putBoolean("clue", clue);
            nbt.putString("ending", ending);
            NbtList observations = new NbtList();
            for (Site site : sites) {
                NbtCompound item = new NbtCompound();
                item.putString("dimension", site.dimension);
                item.putLong("pos", site.position.asLong());
                item.putInt("visits", site.visits);
                observations.add(item);
            }
            nbt.put("sites", observations);
            return nbt;
        }

        private static Memory read(NbtCompound nbt) {
            Memory memory = new Memory();
            memory.phase = Math.clamp(nbt.getInt("phase"), 1, 7);
            memory.trust = Math.clamp(nbt.getInt("trust"), 0, 3);
            memory.encounters = Math.clamp(nbt.getInt("encounters"), 0, 1_000_000);
            memory.matches = Math.clamp(nbt.getInt("matches"), 0, 1_000_000);
            memory.activeSamples = Math.clamp(nbt.getInt("active_samples"), 0, 1_000_000);
            memory.clue = nbt.getBoolean("clue");
            memory.ending = nbt.getString("ending");
            for (NbtElement entry : nbt.getList("sites", NbtElement.COMPOUND_TYPE)) {
                if (entry instanceof NbtCompound site && memory.sites.size() < 24) {
                    memory.sites.add(new Site(site.getString("dimension"), BlockPos.fromLong(site.getLong("pos")),
                            Math.clamp(site.getInt("visits"), 1, 500)));
                }
            }
            return memory;
        }
    }

    private record Site(String dimension, BlockPos position, int visits) {}
}
