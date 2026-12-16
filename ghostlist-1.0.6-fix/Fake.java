package com.ghostlist;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;

/** The crowd of fake online players: shown in the tab list (as ???) and added to the server-list player count. */
public final class Fake {
    static final int MIN = 135;
    private static final Random R = new Random();
    private static final String[] A = {"Dark", "Shadow", "Pro", "xX", "Mine", "Epic", "Noob", "Cool", "Sky", "Fire", "Ice",
            "Ender", "Void", "Zed", "Neo", "Toxic", "Iron", "Nether", "Ghost", "Rage", "Lunar", "Frost", "Blaze", "Crazy"};
    private static final String[] B = {"Wolf", "Gamer", "Slayer", "Craft", "Boy", "King", "YT", "Ninja", "Fox", "Tiger",
            "Knight", "Hunter", "Miner", "Bro", "Pvp", "Lord", "Dragon", "Panda", "Storm", "Rider"};

    private static final Map<UUID, String> list = new LinkedHashMap<>();
    private static MinecraftServer server;

    private Fake() {}

    /** Used by the server-list mixin. */
    public static int count() {
        return list.size();
    }

    static void init(MinecraftServer s) {
        server = s;
        list.clear();
        int n = MIN + R.nextInt(26); // 135 - 160
        while (list.size() < n) add(newName());
    }

    static void clear() {
        list.clear();
        server = null;
    }

    static String newName() {
        while (true) {
            String n = A[R.nextInt(A.length)] + B[R.nextInt(B.length)];
            if (R.nextInt(3) > 0) n += R.nextInt(100);
            if (n.length() > 16 || list.containsValue(n)) continue;
            if (server != null && server.getPlayerManager().getPlayer(n) != null) continue;
            return n;
        }
    }

    private static UUID add(String name) {
        UUID id = UUID.randomUUID();
        list.put(id, name);
        return id;
    }

    /** A random existing fake name (different from `exclude`). */
    static String pick(String exclude) {
        List<String> names = new ArrayList<>(list.values());
        names.remove(exclude);
        return names.isEmpty() ? newName() : names.get(R.nextInt(names.size()));
    }

    /** Packet that adds every fake player to a client's tab list (all shown as ???). */
    static PlayerListS2CPacket addPacket(Collection<UUID> ids) {
        List<ServerPlayerEntity> packetPlayers = new ArrayList<>();
        for (UUID id : ids) {
            String name = list.get(id);
            if (name == null) continue;
            // 1.21.11's packet constructor takes ServerPlayerEntity objects, not Entry records.
            // These temporary objects are only used to produce packet entries; they are never spawned.
            packetPlayers.add(new ServerPlayerEntity(server, server.getOverworld(),
                    new GameProfile(id, name), SyncedClientOptions.createDefault()));
        }
        return new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.ADD_PLAYER,
                PlayerListS2CPacket.Action.UPDATE_GAME_MODE, PlayerListS2CPacket.Action.UPDATE_LISTED,
                PlayerListS2CPacket.Action.UPDATE_LATENCY, PlayerListS2CPacket.Action.UPDATE_DISPLAY_NAME,
                PlayerListS2CPacket.Action.UPDATE_LIST_ORDER, PlayerListS2CPacket.Action.UPDATE_HAT), packetPlayers);
    }

    static PlayerListS2CPacket addAllPacket() {
        return addPacket(new ArrayList<>(list.keySet()));
    }

    /** A new fake player joins: tab list + count go up. Returns the name. */
    static String join() {
        String name = newName();
        UUID id = add(name);
        server.getPlayerManager().sendToAll(addPacket(List.of(id)));
        return name;
    }

    /** Removes a fake player from the tab list and the count. */
    static void remove(String name) {
        for (Map.Entry<UUID, String> e : list.entrySet()) {
            if (e.getValue().equals(name)) {
                UUID id = e.getKey();
                list.remove(id);
                server.getPlayerManager().sendToAll(new PlayerRemoveS2CPacket(List.of(id)));
                return;
            }
        }
    }

    /** Removes a random fake player (someone really died: the count drops by one). */
    static String removeRandom() {
        if (list.isEmpty()) return null;
        String name = pick(null);
        remove(name);
        return name;
    }
}
