package com.lvs.controlyourstar.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record StrikeLogEntry(String skillTitle, int x, int y, int z, String operatorName, long gameTime) {
    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Skill", skillTitle);
        tag.putInt("X", x);
        tag.putInt("Y", y);
        tag.putInt("Z", z);
        tag.putString("Operator", operatorName);
        tag.putLong("Time", gameTime);
        return tag;
    }

    public static StrikeLogEntry fromNbt(CompoundTag tag) {
        return new StrikeLogEntry(
                tag.getStringOr("Skill", ""),
                tag.getIntOr("X", 0),
                tag.getIntOr("Y", 0),
                tag.getIntOr("Z", 0),
                tag.getStringOr("Operator", ""),
                tag.getLongOr("Time", 0L)
        );
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(skillTitle, 64);
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeUtf(operatorName, 64);
        buf.writeLong(gameTime);
    }

    public static StrikeLogEntry read(FriendlyByteBuf buf) {
        return new StrikeLogEntry(
                buf.readUtf(64),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readUtf(64),
                buf.readLong()
        );
    }
}
