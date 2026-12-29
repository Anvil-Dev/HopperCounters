package dev.anvilcraft.rg.hoppercounters.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.anvilcraft.rg.hoppercounters.HopperCountersServerRules;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounter;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounterManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * Registers Carpet's {@code /counter} and TIS's {@code /xcounter} commands via NeoForge's
 * {@link RegisterCommandsEvent}.
 */
public final class CounterCommands {
    private CounterCommands() {
    }

    public static void onRegisterCommands(@NotNull RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        CommandBuildContext buildContext = event.getBuildContext();
        registerCounterCommand(dispatcher);
        registerXCounterCommand(dispatcher, buildContext);
    }

    private static boolean checkCountersEnabled(@NotNull CommandSourceStack source) {
        if (!HopperCountersServerRules.hopperCounters) {
            source.sendFailure(Component.literal("Hopper counters are disabled. Enable the 'hopperCounters' rule via /rg."));
            return false;
        }
        return true;
    }

    private static void registerCounterCommand(@NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("counter")
            .executes(ctx -> listAllCounters(ctx.getSource(), false))
            .then(Commands.literal("reset")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(ctx -> {
                    if (!checkCountersEnabled(ctx.getSource())) return 0;
                    MinecraftServer server = ctx.getSource().getServer();
                    HopperCounterManager.getInstance().resetAll(server);
                    ctx.getSource().sendSuccess(
                        () -> Component.literal("Reset all hopper counters.").withStyle(ChatFormatting.YELLOW),
                        true
                    );
                    return 1;
                })
            );

        for (DyeColor color : DyeColor.values()) {
            root.then(Commands.literal(color.getName())
                .executes(ctx -> showColorCounter(ctx.getSource(), color, false))
                .then(Commands.literal("realtime")
                    .executes(ctx -> showColorCounter(ctx.getSource(), color, true))
                )
                .then(Commands.literal("reset")
                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    .executes(ctx -> {
                        if (!checkCountersEnabled(ctx.getSource())) return 0;
                        MinecraftServer server = ctx.getSource().getServer();
                        HopperCounterManager.getInstance().resetColor(server, color);
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("Reset ")
                                .append(Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color)))
                                .append(Component.literal(" hopper counter.").withStyle(ChatFormatting.YELLOW)),
                            true
                        );
                        return 1;
                    })
                )
            );
        }

        dispatcher.register(root);
    }

    private static void registerXCounterCommand(
        @NotNull CommandDispatcher<CommandSourceStack> dispatcher,
        @NotNull CommandBuildContext buildContext
    ) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("xcounter")
            .executes(ctx -> showXCounterStatus(ctx.getSource()));

        // /xcounter compare <color1> <color2> [realtime]
        LiteralArgumentBuilder<CommandSourceStack> compareBranch = Commands.literal("compare");
        for (DyeColor color1 : DyeColor.values()) {
            LiteralArgumentBuilder<CommandSourceStack> c1Node = Commands.literal(color1.getName());
            for (DyeColor color2 : DyeColor.values()) {
                c1Node.then(Commands.literal(color2.getName())
                    .executes(ctx -> compareCounters(ctx.getSource(), color1, color2, false))
                    .then(Commands.literal("realtime")
                        .executes(ctx -> compareCounters(ctx.getSource(), color1, color2, true))
                    )
                );
            }
            compareBranch.then(c1Node);
        }
        root.then(compareBranch);

        // /xcounter broadcast <on|off|realtime|gametime|interval <ticks>|color <color|all>>
        LiteralArgumentBuilder<CommandSourceStack> broadcastBranch = Commands.literal("broadcast")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
            .then(Commands.literal("on").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastEnabled(true);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Hopper counter broadcast enabled.").withStyle(ChatFormatting.GREEN),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("off").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastEnabled(false);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Hopper counter broadcast disabled.").withStyle(ChatFormatting.RED),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("realtime").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastRealtime(true);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Hopper counter broadcast set to realtime.").withStyle(ChatFormatting.AQUA),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("gametime").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastRealtime(false);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Hopper counter broadcast set to gametime.").withStyle(ChatFormatting.AQUA),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("interval")
                .then(Commands.argument("ticks", IntegerArgument.integer(20, 72000))
                    .executes(ctx -> {
                        if (!checkCountersEnabled(ctx.getSource())) return 0;
                        int ticks = IntegerArgument.getInteger(ctx, "ticks");
                        HopperCounterManager.getInstance().setBroadcastIntervalTicks(ticks);
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("Broadcast interval set to " + ticks + " ticks.").withStyle(ChatFormatting.AQUA),
                            true
                        );
                        return 1;
                    })
                )
            );

        LiteralArgumentBuilder<CommandSourceStack> broadcastColorBranch = Commands.literal("color")
            .then(Commands.literal("all").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastColor(null);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Broadcast target set to all active colors.").withStyle(ChatFormatting.AQUA),
                    true
                );
                return 1;
            }));
        for (DyeColor color : DyeColor.values()) {
            broadcastColorBranch.then(Commands.literal(color.getName()).executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastColor(color);
                ctx.getSource().sendSuccess(
                    () -> Component.literal("Broadcast target set to ")
                        .append(Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color))),
                    true
                );
                return 1;
            }));
        }
        broadcastBranch.then(broadcastColorBranch);
        root.then(broadcastBranch);

        // /xcounter reset <color> [<item>]
        LiteralArgumentBuilder<CommandSourceStack> resetBranch = Commands.literal("reset")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
        for (DyeColor color : DyeColor.values()) {
            resetBranch.then(Commands.literal(color.getName())
                .executes(ctx -> {
                    if (!checkCountersEnabled(ctx.getSource())) return 0;
                    HopperCounterManager.getInstance().resetColor(ctx.getSource().getServer(), color);
                    ctx.getSource().sendSuccess(
                        () -> Component.literal("Reset ")
                            .append(Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color)))
                            .append(Component.literal(" counter.").withStyle(ChatFormatting.YELLOW)),
                        true
                    );
                    return 1;
                })
                .then(Commands.argument("item", ItemArgument.item())
                    .executes(ctx -> {
                        if (!checkCountersEnabled(ctx.getSource())) return 0;
                        Item item = ItemArgument.getItem(ctx, "item").item().value();
                        boolean removed = HopperCounterManager.getInstance().resetItem(color, item);
                        if (removed) {
                            ctx.getSource().sendSuccess(
                                () -> Component.literal("Removed ")
                                    .append(item.getName(new ItemStack(item)).copy().withStyle(ChatFormatting.AQUA))
                                    .append(Component.literal(" from "))
                                    .append(Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color)))
                                    .append(Component.literal(" counter.")),
                                true
                            );
                            return 1;
                        }
                        ctx.getSource().sendFailure(
                            Component.literal("Item not found in " + color.getName() + " counter.")
                        );
                        return 0;
                    })
                )
            );
        }
        root.then(resetBranch);

        dispatcher.register(root);
    }

    private static int listAllCounters(@NotNull CommandSourceStack source, boolean realtime) {
        if (!checkCountersEnabled(source)) return 0;
        MinecraftServer server = source.getServer();
        List<HopperCounter> active = HopperCounterManager.getInstance().getActiveCounters();
        if (active.isEmpty()) {
            source.sendSuccess(
                () -> Component.literal("No active hopper counters.").withStyle(ChatFormatting.GRAY),
                false
            );
            return 0;
        }
        source.sendSuccess(
            () -> Component.literal("=== Active Hopper Counters ===").withStyle(ChatFormatting.GOLD),
            false
        );
        for (HopperCounter counter : active) {
            source.sendSuccess(() -> counter.formatCompactLine(server, realtime), false);
        }
        return active.size();
    }

    private static int showColorCounter(@NotNull CommandSourceStack source, @NotNull DyeColor color, boolean realtime) {
        if (!checkCountersEnabled(source)) return 0;
        MinecraftServer server = source.getServer();
        HopperCounter counter = HopperCounterManager.getInstance().getCounter(color);
        for (Component line : counter.formatReport(server, realtime)) {
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int showXCounterStatus(@NotNull CommandSourceStack source) {
        if (!checkCountersEnabled(source)) return 0;
        HopperCounterManager manager = HopperCounterManager.getInstance();
        String target = manager.getBroadcastColor() == null ? "all" : manager.getBroadcastColor().getName();
        String mode = manager.isBroadcastRealtime() ? "realtime" : "gametime";
        source.sendSuccess(
            () -> Component.literal("[xcounter] Broadcast: ").withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal(manager.isBroadcastEnabled() ? "ON" : "OFF")
                    .withStyle(manager.isBroadcastEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(Component.literal(" | Interval: " + manager.getBroadcastIntervalTicks() + "t | Target: " + target + " (" + mode + ")")
                    .withStyle(ChatFormatting.GRAY)),
            false
        );
        return listAllCounters(source, manager.isBroadcastRealtime());
    }

    private static int compareCounters(
        @NotNull CommandSourceStack source,
        @NotNull DyeColor color1,
        @NotNull DyeColor color2,
        boolean realtime
    ) {
        if (!checkCountersEnabled(source)) return 0;
        MinecraftServer server = source.getServer();
        HopperCounter c1 = HopperCounterManager.getInstance().getCounter(color1);
        HopperCounter c2 = HopperCounterManager.getInstance().getCounter(color2);
        double r1 = c1.getRatePerHour(server, realtime);
        double r2 = c2.getRatePerHour(server, realtime);
        double diff = r1 - r2;
        String ratio = r2 > 0.0 ? String.format(Locale.ROOT, "%.2fx", r1 / r2) : "N/A";
        String mode = realtime ? "realtime" : "gametime";

        source.sendSuccess(
            () -> Component.literal("[xcounter compare (" + mode + ")] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(color1.getName()).withStyle(HopperCounter.toChatFormatting(color1)))
                .append(Component.literal(String.format(Locale.ROOT, " %.1f/h vs ", r1)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(color2.getName()).withStyle(HopperCounter.toChatFormatting(color2)))
                .append(Component.literal(String.format(Locale.ROOT, " %.1f/h | Delta: %+.1f/h | Ratio: %s", r2, diff, ratio))
                    .withStyle(ChatFormatting.AQUA)),
            false
        );
        return 1;
    }
}
