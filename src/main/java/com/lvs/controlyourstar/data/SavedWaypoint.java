package com.lvs.controlyourstar.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record SavedWaypoint(String name, int x, int y, int z, boolean autoY, String dimension) {
    public static final int MAX_NAME_LENGTH = 28;

    public SavedWaypoint {
        name = sanitizeName(name);
        if (dimension == null || dimension.isBlank()) {
            dimension = "minecraft:overworld";
        }
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "Waypoint";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "Waypoint";
        }
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        tag.putInt("X", x);
        tag.putInt("Y", y);
        tag.putInt("Z", z);
        tag.putBoolean("AutoY", autoY);
        tag.putString("Dim", dimension);
        return tag;
    }

    public static SavedWaypoint fromNbt(CompoundTag tag) {
        return new SavedWaypoint(
                tag.getStringOr("Name", ""),
                tag.getIntOr("X", 0),
                tag.getIntOr("Y", 0),
                tag.getIntOr("Z", 0),
                tag.getBooleanOr("AutoY", true),
                tag.getStringOr("Dim", "minecraft:overworld")
        );
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(name, MAX_NAME_LENGTH);
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeBoolean(autoY);
        buf.writeUtf(dimension, 128);
    }

    public static SavedWaypoint read(FriendlyByteBuf buf) {
        return new SavedWaypoint(
                buf.readUtf(MAX_NAME_LENGTH),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readBoolean(),
                buf.readUtf(128)
        );
    }
}
