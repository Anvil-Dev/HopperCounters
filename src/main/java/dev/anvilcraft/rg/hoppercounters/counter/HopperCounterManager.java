package dev.anvilcraft.rg.hoppercounters.counter;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central manager for all 16 wool-color {@link HopperCounter}s and {@code /xcounter} broadcast state.
 */
public final class HopperCounterManager {
    private static final HopperCounterManager INSTANCE = new HopperCounterManager();

    private static final Map<Block, DyeColor> WOOL_TO_COLOR = new LinkedHashMap<>();

    static {
        for (DyeColor color : DyeColor.values()) {
            WOOL_TO_COLOR.put(Blocks.WOOL.pick(color), color);
        }
    }

    private final EnumMap<DyeColor, HopperCounter> counters = new EnumMap<>(DyeColor.class);

    // /xcounter broadcast state
    private boolean broadcastEnabled = false;
    private int broadcastIntervalTicks = 200;
    private @Nullable DyeColor broadcastColor = null;
    private boolean broadcastRealtime = false;

    private HopperCounterManager() {
        for (DyeColor color : DyeColor.values()) {
            this.counters.put(color, new HopperCounter(color));
        }
    }

    public static HopperCounterManager getInstance() {
        return INSTANCE;
    }

    public static @NotNull Block[] getWoolBlocks() {
        return WOOL_TO_COLOR.keySet().toArray(new Block[0]);
    }

    public static @Nullable DyeColor getWoolColor(@NotNull BlockState state) {
        return WOOL_TO_COLOR.get(state.getBlock());
    }

    public static @Nullable DyeColor getWoolColor(@NotNull Block block) {
        return WOOL_TO_COLOR.get(block);
    }

    public @NotNull HopperCounter getCounter(@NotNull DyeColor color) {
        return this.counters.get(color);
    }

    public void record(@NotNull MinecraftServer server, @NotNull DyeColor color, @NotNull ItemStack stack) {
        this.counters.get(color).add(server, stack);
    }

    public void record(@NotNull MinecraftServer server, @NotNull DyeColor color, @NotNull Item item, long count) {
        this.counters.get(color).add(server, item, count);
    }

    public void resetAll(@NotNull MinecraftServer server) {
        for (HopperCounter counter : this.counters.values()) {
            counter.reset(server);
        }
    }

    public void resetColor(@NotNull MinecraftServer server, @NotNull DyeColor color) {
        this.counters.get(color).reset(server);
    }

    public boolean resetItem(@NotNull DyeColor color, @NotNull Item item) {
        return this.counters.get(color).resetItem(item);
    }

    public @NotNull List<HopperCounter> getActiveCounters() {
        List<HopperCounter> active = new ArrayList<>();
        for (HopperCounter counter : this.counters.values()) {
            if (counter.hasItems()) {
                active.add(counter);
            }
        }
        return active;
    }

    // --- /xcounter broadcast controls ---

    public boolean isBroadcastEnabled() {
        return this.broadcastEnabled;
    }

    public void setBroadcastEnabled(boolean enabled) {
        this.broadcastEnabled = enabled;
    }

    public int getBroadcastIntervalTicks() {
        return this.broadcastIntervalTicks;
    }

    public void setBroadcastIntervalTicks(int intervalTicks) {
        this.broadcastIntervalTicks = Math.max(20, Math.min(72000, intervalTicks));
    }

    public @Nullable DyeColor getBroadcastColor() {
        return this.broadcastColor;
    }

    public void setBroadcastColor(@Nullable DyeColor color) {
        this.broadcastColor = color;
    }

    public boolean isBroadcastRealtime() {
        return this.broadcastRealtime;
    }

    public void setBroadcastRealtime(boolean realtime) {
        this.broadcastRealtime = realtime;
    }

    public void onServerTickPost(@NotNull ServerTickEvent.Post event) {
        if (!this.broadcastEnabled) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % this.broadcastIntervalTicks != 0) {
            return;
        }
        List<HopperCounter> targets = new ArrayList<>();
        if (this.broadcastColor != null) {
            HopperCounter c = this.counters.get(this.broadcastColor);
            if (c.hasItems()) {
                targets.add(c);
            }
        } else {
            targets.addAll(this.getActiveCounters());
        }
        if (targets.isEmpty()) {
            return;
        }
        for (HopperCounter counter : targets) {
            Component msg = Component.literal("[xcounter] ").withStyle(ChatFormatting.DARK_AQUA)
                .append(counter.formatCompactLine(server, this.broadcastRealtime));
            server.getPlayerList().broadcastSystemMessage(msg, false);
        }
    }

    public void onServerStopping(@NotNull ServerStoppingEvent event) {
        for (HopperCounter counter : this.counters.values()) {
            counter.clearCompletely();
        }
        this.broadcastEnabled = false;
    }
}
