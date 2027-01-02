package dev.anvilcraft.rg.hoppercounters.counter;

import dev.anvilcraft.rg.api.server.TranslationUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tracks counted items, start tick/timestamp, and items/hour rates for a single wool color counter.
 */
public final class HopperCounter {
    private final DyeColor color;
    private final Map<Item, Long> itemCounts = new LinkedHashMap<>();
    private long startTick = -1L;
    private long startMillis = -1L;

    public HopperCounter(@NotNull DyeColor color) {
        this.color = color;
    }

    public @NotNull DyeColor getColor() {
        return this.color;
    }

    public synchronized void add(@NotNull MinecraftServer server, @NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        this.add(server, stack.getItem(), stack.getCount());
    }

    public synchronized void add(@NotNull MinecraftServer server, @NotNull Item item, long count) {
        if (count <= 0L) {
            return;
        }
        if (this.startTick < 0L) {
            this.startTick = server.getTickCount();
            this.startMillis = System.currentTimeMillis();
        }
        this.itemCounts.merge(item, count, Long::sum);
    }

    public synchronized void reset(@NotNull MinecraftServer server) {
        this.itemCounts.clear();
        this.startTick = server.getTickCount();
        this.startMillis = System.currentTimeMillis();
    }

    public synchronized void clearCompletely() {
        this.itemCounts.clear();
        this.startTick = -1L;
        this.startMillis = -1L;
    }

    public synchronized boolean resetItem(@NotNull Item item) {
        return this.itemCounts.remove(item) != null;
    }

    public synchronized long getTotalItems() {
        long total = 0L;
        for (long count : this.itemCounts.values()) {
            total += count;
        }
        return total;
    }

    public synchronized boolean hasItems() {
        return !this.itemCounts.isEmpty();
    }

    public synchronized long getStartTick() {
        return this.startTick;
    }

    public synchronized long getStartMillis() {
        return this.startMillis;
    }

    public synchronized @NotNull Map<Item, Long> getItemCountsSnapshot() {
        return new LinkedHashMap<>(this.itemCounts);
    }

    /**
     * Computes elapsed minutes using either game ticks (20 ticks/sec) or wall-clock time.
     */
    public synchronized double getElapsedMinutes(@NotNull MinecraftServer server, boolean realtime) {
        if (this.startTick < 0L) {
            return 0.0;
        }
        if (realtime) {
            long elapsedMs = Math.max(1L, System.currentTimeMillis() - this.startMillis);
            return elapsedMs / 60_000.0;
        }
        long elapsedTicks = Math.max(1L, server.getTickCount() - this.startTick);
        return elapsedTicks / 1200.0;
    }

    /**
     * Computes total items/hour rate.
     */
    public synchronized double getRatePerHour(@NotNull MinecraftServer server, boolean realtime) {
        long total = this.getTotalItems();
        if (total == 0L || this.startTick < 0L) {
            return 0.0;
        }
        double minutes = this.getElapsedMinutes(server, realtime);
        return minutes <= 0.0 ? 0.0 : (total / minutes) * 60.0;
    }

    /**
     * Formats a detailed report for {@code /counter <color> [realtime]}.
     */
    public synchronized @NotNull List<Component> formatReport(@NotNull MinecraftServer server, boolean realtime) {
        List<Component> lines = new ArrayList<>();
        String colorName = this.color.getName();
        ChatFormatting colorFmt = toChatFormatting(this.color);

        if (this.itemCounts.isEmpty()) {
            lines.add(
                Component.literal("[" + colorName + "] ").withStyle(colorFmt)
                    .append(TranslationUtil.trans("hopper_counters.command.counter.empty").withStyle(ChatFormatting.GRAY))
            );
            return lines;
        }

        long total = this.getTotalItems();
        double minutes = this.getElapsedMinutes(server, realtime);
        double perHour = minutes <= 0.0 ? 0.0 : (total / minutes) * 60.0;
        Component modeTag = TranslationUtil.trans(
            realtime ? "hopper_counters.command.mode.realtime" : "hopper_counters.command.mode.gametime"
        );

        MutableComponent header = Component.literal("[" + colorName + "] ").withStyle(colorFmt, ChatFormatting.BOLD)
            .append(TranslationUtil.trans(
                "hopper_counters.command.counter.summary",
                String.valueOf(total),
                String.format(Locale.ROOT, "%.1f", perHour),
                String.format(Locale.ROOT, "%.2f", minutes),
                modeTag
            ).withStyle(ChatFormatting.WHITE));
        lines.add(header);

        List<Map.Entry<Item, Long>> sorted = new ArrayList<>(this.itemCounts.entrySet());
        sorted.sort(Comparator.<Map.Entry<Item, Long>>comparingLong(Map.Entry::getValue).reversed());

        for (Map.Entry<Item, Long> entry : sorted) {
            Item item = entry.getKey();
            long count = entry.getValue();
            double itemRate = minutes <= 0.0 ? 0.0 : (count / minutes) * 60.0;
            MutableComponent row = Component.literal("  - ").withStyle(ChatFormatting.DARK_GRAY)
                .append(TranslationUtil.trans(
                    "hopper_counters.command.counter.row",
                    item.getName(new ItemStack(item)).copy().withStyle(ChatFormatting.AQUA),
                    String.valueOf(count),
                    String.format(Locale.ROOT, "%.1f", itemRate)
                ).withStyle(ChatFormatting.GRAY));
            lines.add(row);
        }
        return lines;
    }

    /**
     * Formats a compact one-line summary for {@code /counter} and {@code /xcounter} broadcasts.
     */
    public synchronized @NotNull Component formatCompactLine(@NotNull MinecraftServer server, boolean realtime) {
        long total = this.getTotalItems();
        double minutes = this.getElapsedMinutes(server, realtime);
        double perHour = minutes <= 0.0 ? 0.0 : (total / minutes) * 60.0;
        return Component.literal("[" + this.color.getName() + "] ").withStyle(toChatFormatting(this.color), ChatFormatting.BOLD)
            .append(TranslationUtil.trans(
                "hopper_counters.command.counter.compact",
                String.valueOf(total),
                String.format(Locale.ROOT, "%.1f", perHour),
                String.format(Locale.ROOT, "%.2f", minutes)
            ).withStyle(ChatFormatting.WHITE));
    }

    public static @NotNull ChatFormatting toChatFormatting(@NotNull DyeColor color) {
        return switch (color) {
            case WHITE -> ChatFormatting.WHITE;
            case ORANGE, BROWN -> ChatFormatting.GOLD;
            case MAGENTA, PINK -> ChatFormatting.LIGHT_PURPLE;
            case LIGHT_BLUE -> ChatFormatting.AQUA;
            case YELLOW -> ChatFormatting.YELLOW;
            case LIME -> ChatFormatting.GREEN;
            case GRAY -> ChatFormatting.DARK_GRAY;
            case LIGHT_GRAY -> ChatFormatting.GRAY;
            case CYAN -> ChatFormatting.DARK_AQUA;
            case PURPLE -> ChatFormatting.DARK_PURPLE;
            case BLUE -> ChatFormatting.BLUE;
            case GREEN -> ChatFormatting.DARK_GREEN;
            case RED -> ChatFormatting.RED;
            case BLACK -> ChatFormatting.DARK_GRAY;
        };
    }
}
