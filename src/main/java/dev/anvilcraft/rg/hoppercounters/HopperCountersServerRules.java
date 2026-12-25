package dev.anvilcraft.rg.hoppercounters;

import dev.anvilcraft.rg.api.RGEnvironment;
import dev.anvilcraft.rg.api.Rule;
import dev.anvilcraft.rg.api.server.RGServerRules;

/**
 * RollingGate server rules for HopperCounters.
 */
@RGServerRules(value = HopperCounters.MOD_ID, languages = {"zh_cn", "en_us"})
public final class HopperCountersServerRules {
    public static final String CATEGORY_HOPPER = "hopper";
    public static final String CATEGORY_CREATIVE = "creative";

    private HopperCountersServerRules() {
    }

    @Rule(env = RGEnvironment.SERVER, categories = {CATEGORY_HOPPER})
    public static boolean hopperCounters = false;

    @Rule(env = RGEnvironment.SERVER, categories = {CATEGORY_HOPPER})
    public static boolean hopperCountersUnlimitedSpeed = false;

    @Rule(env = RGEnvironment.SERVER, categories = {CATEGORY_HOPPER, CATEGORY_CREATIVE})
    public static boolean hopperNoItemCost = false;

    @Rule(env = RGEnvironment.SERVER, categories = {CATEGORY_HOPPER})
    public static boolean hopperSuctionDisabled = false;

    @Rule(env = RGEnvironment.SERVER, categories = {CATEGORY_HOPPER})
    public static boolean hopperMinecartItemTransfer = false;
}
