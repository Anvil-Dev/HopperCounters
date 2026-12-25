package dev.anvilcraft.rg.hoppercounters;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.rg.hoppercounters.capability.WoolCounterResourceHandler;
import dev.anvilcraft.rg.hoppercounters.command.CounterCommands;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounterManager;
import dev.anvilcraft.rg.hoppercounters.handler.HopperMinecartHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

/**
 * HopperCounters mod entrypoint: registers NeoForge wool counter capabilities,
 * {@code /counter} &amp; {@code /xcounter} commands, and minecart/broadcast tick handlers.
 */
@Mod(HopperCounters.MOD_ID)
public final class HopperCounters {
    public static final String MOD_ID = "hopper_counters";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HopperCounters(@NotNull IEventBus modEventBus) {
        modEventBus.addListener(this::onRegisterCapabilities);

        HopperCounterManager manager = HopperCounterManager.getInstance();
        NeoForge.EVENT_BUS.addListener(CounterCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(HopperMinecartHandler.getInstance()::onEntityTickPost);
        NeoForge.EVENT_BUS.addListener(manager::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(manager::onServerStopping);

        LOGGER.info("HopperCounters initialized");
    }

    private void onRegisterCapabilities(@NotNull RegisterCapabilitiesEvent event) {
        event.registerBlock(
            Capabilities.Item.BLOCK,
            (level, pos, state, blockEntity, side) -> {
                if (!HopperCountersServerRules.hopperCounters || !(level instanceof ServerLevel serverLevel)) {
                    return null;
                }
                DyeColor color = HopperCounterManager.getWoolColor(state);
                if (color == null) {
                    return null;
                }
                return new WoolCounterResourceHandler(serverLevel.getServer(), color);
            },
            HopperCounterManager.getWoolBlocks()
        );
    }
}
