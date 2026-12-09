package com.lvs.controlyourstar.block.entity;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.data.SavedWaypoint;
import com.lvs.controlyourstar.data.StrikeLogEntry;
import com.lvs.controlyourstar.item.CoordinateCardItem;
import com.lvs.controlyourstar.menu.OrbitalConsoleMenu;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.api.SkillApi;
import cyou.rimuru.rimulib.skill.Power;
import cyou.rimuru.rimulib.skill.Skill;
import cyou.rimuru.rimulib.skill.Tuning;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class OrbitalConsoleBlockEntity extends BlockEntity implements ExtendedScreenHandlerFactory<BlockPos> {
    public static final int MAX_WAYPOINTS = 32;
    public static final int MAX_LOGS = 10;

    private final SimpleContainer remoteContainer = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return TssBridge.isStellarRemote(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            OrbitalConsoleBlockEntity.this.setChanged();
            syncBlockState();
            syncToClients();
        }
    };

    private int targetX;
    private int targetY = 64;
    private int targetZ;
    private boolean autoSurfaceY = true;
    private boolean initializedCoords = false;

    private int selectedSkillIndex = 0;
    private float power = 1.0f;
    private float damage = 100.0f;
    private float speed = 1.0f;
    private float width = 1.0f;
    private int color = 0xFF4FC3F7;
    private boolean filmsForAll = false;
    private boolean armed = false;
    private boolean breakBlocks = true;
    private boolean eraseAll = false;

    private final List<SavedWaypoint> waypoints = new ArrayList<>();
    private final List<StrikeLogEntry> logs = new ArrayList<>();

    public OrbitalConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ORBITAL_CONSOLE_BE.get(), pos, state);
        this.targetX = pos.getX() + 128;
        this.targetY = pos.getY();
        this.targetZ = pos.getZ();
        initDefaultSkillTuning();
    }

    public static float sanitizePower(float loaded, float min, float max, float initial) {
        if (Float.isNaN(loaded) || Float.isInfinite(loaded) || loaded < min - 1.0e-3f || loaded > max + 1.0e-3f) {
            return initial;
        }
        return loaded;
    }

    private void initDefaultSkillTuning() {
        List<Skill> skills = TssBridge.getSkills();
        if (!skills.isEmpty()) {
            Skill first = skills.get(0);
            Tuning initial = SkillApi.tuning(first);
            this.selectedSkillIndex = SkillApi.index(first);
            this.power = initial.power();
            this.damage = initial.damage();
            this.speed = initial.speed();
            this.width = initial.width();
            this.color = first.color();
        }
    }

    private boolean sanitizeSkillTuning() {
        Skill skill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, this.selectedSkillIndex);
        if (skill == null) {
            List<Skill> skills = TssBridge.getSkills();
            if (skills.isEmpty()) {
                return false;
            }
            skill = skills.get(0);
            this.selectedSkillIndex = SkillApi.index(skill);
        }
        Tuning initial = SkillApi.tuning(skill);
        Power powerSpec = Tuning.power(skill);
        Power speedSpec = Tuning.speed(skill);
        boolean changed = false;

        if (powerSpec != null) {
            float sanitizedPower = sanitizePower(this.power, powerSpec.min(), powerSpec.max(), initial.power());
            if (Math.abs(sanitizedPower - this.power) > 1.0e-4f) {
                this.power = sanitizedPower;
                changed = true;
            }
        }
        if (speedSpec != null) {
            float sanitizedSpeed = sanitizePower(this.speed, speedSpec.min(), speedSpec.max(), initial.speed());
            if (Math.abs(sanitizedSpeed - this.speed) > 1.0e-4f) {
                this.speed = sanitizedSpeed;
                changed = true;
            }
        }
        if ((this.color & 0x00FFFFFF) == 0 && (skill.color() & 0x00FFFFFF) != 0) {
            this.color = skill.color();
            changed = true;
        }
        return changed;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level != null && !level.isClientSide()) {
            boolean dirty = false;
            if (!initializedCoords) {
                this.targetX = worldPosition.getX() + 128;
                this.targetY = worldPosition.getY();
                this.targetZ = worldPosition.getZ();
                this.initializedCoords = true;
                dirty = true;
            }
            if (sanitizeSkillTuning()) {
                dirty = true;
            }
            if (dirty) {
                setChanged();
                syncToClients();
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            ItemStack docked = getDockedRemote();
            if (!docked.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, docked);
                remoteContainer.setItem(0, ItemStack.EMPTY);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    public Container getRemoteContainer() {
        return remoteContainer;
    }

    public ItemStack getDockedRemote() {
        return remoteContainer.getItem(0);
    }

    public void setDockedRemote(ItemStack stack) {
        remoteContainer.setItem(0, stack);
    }

    public ItemStack extractDockedRemote() {
        ItemStack stack = remoteContainer.getItem(0);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        remoteContainer.setItem(0, ItemStack.EMPTY);
        return copy;
    }

    public boolean hasRemoteInSlot() {
        return TssBridge.isStellarRemote(remoteContainer.getItem(0));
    }

    public boolean canOperate(Player player) {
        return !ModConfig.REQUIRE_REMOTE_IN_SLOT.get() || hasRemoteInSlot();
    }

    public int getTargetX() {
        return targetX;
    }

    public int getTargetY() {
        return targetY;
    }

    public int getTargetZ() {
        return targetZ;
    }

    public boolean isAutoSurfaceY() {
        return autoSurfaceY;
    }

    public int getSelectedSkillIndex() {
        return selectedSkillIndex;
    }

    public float getPower() {
        return power;
    }

    public float getDamage() {
        return damage;
    }

    public float getSpeed() {
        return speed;
    }

    public float getWidth() {
        return width;
    }

    public int getColor() {
        return color;
    }

    public boolean isFilmsForAll() {
        return filmsForAll;
    }

    public boolean isArmed() {
        return armed;
    }

    public boolean isBreakBlocks() {
        return breakBlocks;
    }

    public boolean isEraseAll() {
        return eraseAll;
    }

    public List<SavedWaypoint> getWaypoints() {
        return Collections.unmodifiableList(waypoints);
    }

    public List<StrikeLogEntry> getLogs() {
        return Collections.unmodifiableList(logs);
    }

    public void loadClientMirrorLists(List<SavedWaypoint> newWaypoints, List<StrikeLogEntry> newLogs) {
        this.waypoints.clear();
        this.waypoints.addAll(newWaypoints);
        this.logs.clear();
        this.logs.addAll(newLogs);
    }

    private int clampBuildY(int y) {
        int minY = level != null ? level.getMinY() : -64;
        int maxY = level != null ? level.getMaxY() : 320;
        return Math.max(minY, Math.min(maxY, y));
    }

    public void updateState(
            int targetX,
            int targetY,
            int targetZ,
            boolean autoSurfaceY,
            int selectedSkillIndex,
            float power,
            float damage,
            float speed,
            float width,
            int color,
            boolean filmsForAll,
            boolean armed,
            boolean breakBlocks,
            boolean eraseAll
    ) {
        this.targetX = targetX;
        this.targetY = clampBuildY(targetY);
        this.targetZ = targetZ;
        this.autoSurfaceY = autoSurfaceY;
        this.selectedSkillIndex = selectedSkillIndex;
        this.power = power;
        this.damage = damage;
        this.speed = speed;
        this.width = width;
        this.color = color;
        this.filmsForAll = filmsForAll;
        this.armed = armed;
        this.breakBlocks = breakBlocks;
        this.eraseAll = eraseAll;
        this.initializedCoords = true;
        setChanged();
        syncBlockState();
        syncToClients();
    }

    public void setTargetCoords(int x, int y, int z, boolean autoY) {
        this.targetX = x;
        this.targetY = clampBuildY(y);
        this.targetZ = z;
        this.autoSurfaceY = autoY;
        this.initializedCoords = true;
        setChanged();
        syncToClients();
    }

    public boolean addWaypoint(SavedWaypoint wp) {
        if (wp == null) {
            return false;
        }
        for (int i = 0; i < waypoints.size(); i++) {
            if (waypoints.get(i).name().equalsIgnoreCase(wp.name())) {
                waypoints.set(i, wp);
                setChanged();
                syncToClients();
                return true;
            }
        }
        if (waypoints.size() >= MAX_WAYPOINTS) {
            waypoints.remove(0);
        }
        waypoints.add(wp);
        setChanged();
        syncToClients();
        return true;
    }

    public boolean removeWaypoint(String name) {
        boolean removed = waypoints.removeIf(w -> w.name().equalsIgnoreCase(name));
        if (removed) {
            setChanged();
            syncToClients();
        }
        return removed;
    }

    public void addStrikeLog(String skillTitle, int x, int y, int z, String operatorName) {
        long time = level != null ? level.getGameTime() : 0L;
        logs.add(0, new StrikeLogEntry(skillTitle, x, y, z, operatorName, time));
        while (logs.size() > MAX_LOGS) {
            logs.remove(logs.size() - 1);
        }
        setChanged();
        syncToClients();
    }

    public boolean importFromCoordinateCard(ItemStack card, Player player) {
        SavedWaypoint wp = CoordinateCardItem.readWaypoint(card);
        if (wp == null || level == null) {
            return false;
        }
        String currentDim = level.dimension().identifier().toString();
        if (!wp.dimension().equals(currentDim)) {
            player.displayClientMessage(Component.translatable("message.control_your_star.wrong_dimension", wp.dimension()), true);
            return false;
        }
        addWaypoint(wp);
        setTargetCoords(wp.x(), wp.y(), wp.z(), wp.autoY());
        TssSounds.playWorld(level, worldPosition, TssSounds.confirm(), SoundSource.BLOCKS, 0.85f, 1.0f);
        player.displayClientMessage(Component.translatable("message.control_your_star.card_loaded", wp.name(), wp.x(), wp.y(), wp.z()), true);
        return true;
    }

    private void syncBlockState() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof OrbitalConsoleBlock)) {
            return;
        }
        boolean linked = hasRemoteInSlot();
        if (state.getValue(OrbitalConsoleBlock.LINKED) != linked || state.getValue(OrbitalConsoleBlock.ARMED) != armed) {
            level.setBlock(worldPosition, state
                    .setValue(OrbitalConsoleBlock.LINKED, linked)
                    .setValue(OrbitalConsoleBlock.ARMED, armed), Block.UPDATE_ALL);
        }
    }

    public void syncToClients() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ItemStack docked = remoteContainer.getItem(0);
        if (!docked.isEmpty()) {
            output.store("RemoteStack", ItemStack.CODEC, docked);
        }
        output.putInt("TargetX", targetX);
        output.putInt("TargetY", targetY);
        output.putInt("TargetZ", targetZ);
        output.putBoolean("AutoY", autoSurfaceY);
        output.putBoolean("InitCoords", initializedCoords);
        output.putInt("SkillIdx", selectedSkillIndex);
        output.putFloat("Power", power);
        output.putFloat("Damage", damage);
        output.putFloat("Speed", speed);
        output.putFloat("Width", width);
        output.putInt("Color", color);
        output.putBoolean("FilmsForAll", filmsForAll);
        output.putBoolean("Armed", armed);
        output.putBoolean("BreakBlocks", breakBlocks);
        output.putBoolean("EraseAll", eraseAll);

        ValueOutput.ValueOutputList wpList = output.childrenList("Waypoints");
        for (SavedWaypoint wp : waypoints) {
            ValueOutput item = wpList.addChild();
            item.putString("Name", wp.name());
            item.putInt("X", wp.x());
            item.putInt("Y", wp.y());
            item.putInt("Z", wp.z());
            item.putBoolean("AutoY", wp.autoY());
            item.putString("Dim", wp.dimension());
        }

        ValueOutput.ValueOutputList logList = output.childrenList("Logs");
        for (StrikeLogEntry log : logs) {
            ValueOutput item = logList.addChild();
            item.putString("Skill", log.skillTitle());
            item.putInt("X", log.x());
            item.putInt("Y", log.y());
            item.putInt("Z", log.z());
            item.putString("Operator", log.operatorName());
            item.putLong("Time", log.gameTime());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        remoteContainer.setItem(0, input.read("RemoteStack", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        if (input.getInt("TargetX").isPresent()) {
            targetX = input.getIntOr("TargetX", targetX);
            targetY = input.getIntOr("TargetY", targetY);
            targetZ = input.getIntOr("TargetZ", targetZ);
            autoSurfaceY = input.getBooleanOr("AutoY", true);
            initializedCoords = input.getBooleanOr("InitCoords", false);
        }
        if (input.getInt("SkillIdx").isPresent()) {
            selectedSkillIndex = input.getIntOr("SkillIdx", 0);
            power = input.getFloatOr("Power", 1.0f);
            damage = input.getFloatOr("Damage", 100.0f);
            speed = input.getFloatOr("Speed", 1.0f);
            width = input.getFloatOr("Width", 1.0f);
            color = input.getIntOr("Color", 0xFF4FC3F7);
            filmsForAll = input.getBooleanOr("FilmsForAll", false);
            armed = input.getBooleanOr("Armed", false);
            breakBlocks = input.getBooleanOr("BreakBlocks", true);
            eraseAll = input.getBooleanOr("EraseAll", false);
            sanitizeSkillTuning();
        } else {
            initDefaultSkillTuning();
        }
        waypoints.clear();
        for (ValueInput item : input.childrenListOrEmpty("Waypoints")) {
            waypoints.add(new SavedWaypoint(
                    item.getStringOr("Name", ""),
                    item.getIntOr("X", 0),
                    item.getIntOr("Y", 0),
                    item.getIntOr("Z", 0),
                    item.getBooleanOr("AutoY", true),
                    item.getStringOr("Dim", "minecraft:overworld")
            ));
        }
        logs.clear();
        for (ValueInput item : input.childrenListOrEmpty("Logs")) {
            logs.add(new StrikeLogEntry(
                    item.getStringOr("Skill", ""),
                    item.getIntOr("X", 0),
                    item.getIntOr("Y", 0),
                    item.getIntOr("Z", 0),
                    item.getStringOr("Operator", ""),
                    item.getLongOr("Time", 0L)
            ));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return this.worldPosition;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.control_your_star.orbital_console");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.level().getServer() != null) {
            serverPlayer.level().getServer().execute(() -> {
                if (!serverPlayer.isRemoved() && serverPlayer.containerMenu instanceof OrbitalConsoleMenu) {
                    ModNetwork.sendToPlayer(serverPlayer, S2CConsoleSyncPacket.create(this, serverPlayer));
                }
            });
        }
        return new OrbitalConsoleMenu(containerId, playerInventory, this);
    }
}
