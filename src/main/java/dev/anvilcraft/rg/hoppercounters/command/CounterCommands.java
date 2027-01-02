package dev.anvilcraft.rg.hoppercounters.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.anvilcraft.rg.api.server.TranslationUtil;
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
            source.sendFailure(TranslationUtil.trans("hopper_counters.command.disabled"));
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
                        () -> TranslationUtil.trans("hopper_counters.command.reset.all").withStyle(ChatFormatting.YELLOW),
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
                        Component colorLabel = Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color));
                        ctx.getSource().sendSuccess(
                            () -> TranslationUtil.trans("hopper_counters.command.reset.color", colorLabel)
                                .withStyle(ChatFormatting.YELLOW),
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
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.on").withStyle(ChatFormatting.GREEN),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("off").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastEnabled(false);
                ctx.getSource().sendSuccess(
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.off").withStyle(ChatFormatting.RED),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("realtime").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastRealtime(true);
                ctx.getSource().sendSuccess(
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.realtime").withStyle(ChatFormatting.AQUA),
                    true
                );
                return 1;
            }))
            .then(Commands.literal("gametime").executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastRealtime(false);
                ctx.getSource().sendSuccess(
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.gametime").withStyle(ChatFormatting.AQUA),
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
                            () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.interval", String.valueOf(ticks))
                                .withStyle(ChatFormatting.AQUA),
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
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.target.all").withStyle(ChatFormatting.AQUA),
                    true
                );
                return 1;
            }));
        for (DyeColor color : DyeColor.values()) {
            broadcastColorBranch.then(Commands.literal(color.getName()).executes(ctx -> {
                if (!checkCountersEnabled(ctx.getSource())) return 0;
                HopperCounterManager.getInstance().setBroadcastColor(color);
                Component colorLabel = Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color));
                ctx.getSource().sendSuccess(
                    () -> TranslationUtil.trans("hopper_counters.command.xcounter.broadcast.target.color", colorLabel)
                        .withStyle(ChatFormatting.AQUA),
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
                    Component colorLabel = Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color));
                    ctx.getSource().sendSuccess(
                        () -> TranslationUtil.trans("hopper_counters.command.xcounter.reset.color", colorLabel)
                            .withStyle(ChatFormatting.YELLOW),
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
                            Component itemName = item.getName(new ItemStack(item)).copy().withStyle(ChatFormatting.AQUA);
                            Component colorLabel = Component.literal(color.getName()).withStyle(HopperCounter.toChatFormatting(color));
                            ctx.getSource().sendSuccess(
                                () -> TranslationUtil.trans("hopper_counters.command.xcounter.reset.item", itemName, colorLabel),
                                true
                            );
                            return 1;
                        }
                        ctx.getSource().sendFailure(
                            TranslationUtil.trans("hopper_counters.command.xcounter.reset.item_not_found", color.getName())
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
                () -> TranslationUtil.trans("hopper_counters.command.none_active").withStyle(ChatFormatting.GRAY),
                false
            );
            return 0;
        }
        source.sendSuccess(
            () -> TranslationUtil.trans("hopper_counters.command.list.header").withStyle(ChatFormatting.GOLD),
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
        Component target = manager.getBroadcastColor() == null
            ? TranslationUtil.trans("hopper_counters.command.target.all")
            : Component.literal(manager.getBroadcastColor().getName());
        Component mode = TranslationUtil.trans(
            manager.isBroadcastRealtime() ? "hopper_counters.command.mode.realtime" : "hopper_counters.command.mode.gametime"
        );
        Component state = TranslationUtil.trans(
            manager.isBroadcastEnabled() ? "hopper_counters.command.state.on" : "hopper_counters.command.state.off"
        ).withStyle(manager.isBroadcastEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
        source.sendSuccess(
            () -> TranslationUtil.trans(
                "hopper_counters.command.xcounter.status",
                state,
                String.valueOf(manager.getBroadcastIntervalTicks()),
                target,
                mode
            ).withStyle(ChatFormatting.DARK_AQUA),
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
        String r1Str = String.format(Locale.ROOT, "%.1f", r1);
        String r2Str = String.format(Locale.ROOT, "%.1f", r2);
        String diffStr = String.format(Locale.ROOT, "%+.1f", diff);
        String ratio = r2 > 0.0 ? String.format(Locale.ROOT, "%.2fx", r1 / r2) : "N/A";
        Component mode = TranslationUtil.trans(
            realtime ? "hopper_counters.command.mode.realtime" : "hopper_counters.command.mode.gametime"
        );
        Component c1Label = Component.literal(color1.getName()).withStyle(HopperCounter.toChatFormatting(color1));
        Component c2Label = Component.literal(color2.getName()).withStyle(HopperCounter.toChatFormatting(color2));

        source.sendSuccess(
            () -> TranslationUtil.trans(
                "hopper_counters.command.xcounter.compare",
                mode, c1Label, r1Str, c2Label, r2Str, diffStr, ratio
            ).withStyle(ChatFormatting.GOLD),
            false
        );
        return 1;
    }
}
