package dev.anvilcraft.rg.hoppercounters.handler;

import dev.anvilcraft.rg.hoppercounters.HopperCountersServerRules;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounterManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;

/**
 * Implements Carpet Extra's {@code hopperMinecartItemTransfer} rule via NeoForge's
 * {@link EntityTickEvent.Post} and {@link Capabilities.Item#BLOCK} (zero Mixins).
 */
public final class HopperMinecartHandler {
    private static final HopperMinecartHandler INSTANCE = new HopperMinecartHandler();
    private static final Direction[] PUSH_DIRECTIONS = {
        Direction.DOWN,
        Direction.NORTH,
        Direction.SOUTH,
        Direction.EAST,
        Direction.WEST
    };

    private HopperMinecartHandler() {
    }

    public static HopperMinecartHandler getInstance() {
        return INSTANCE;
    }

    public void onEntityTickPost(@NotNull EntityTickEvent.Post event) {
        if (!HopperCountersServerRules.hopperMinecartItemTransfer) {
            return;
        }
        if (!(event.getEntity() instanceof MinecartHopper minecart)) {
            return;
        }
        if (!(minecart.level() instanceof ServerLevel level) || !minecart.isEnabled()) {
            return;
        }
        // Vanilla hopper transfer cadence (every 8 ticks unless unlimited counter speed applies)
        boolean unlimitedCounter = HopperCountersServerRules.hopperCounters
            && HopperCountersServerRules.hopperCountersUnlimitedSpeed;
        if (!unlimitedCounter && minecart.tickCount % 8 != 0) {
            return;
        }
        boolean woolOnly = unlimitedCounter && (minecart.tickCount % 8 != 0);

        BlockPos origin = minecart.blockPosition();
        for (Direction dir : PUSH_DIRECTIONS) {
            BlockPos targetPos = origin.relative(dir);
            if (this.tryPushInto(level, minecart, targetPos, dir.getOpposite(), woolOnly)) {
                return;
            }
        }
    }

    private boolean tryPushInto(
        @NotNull ServerLevel level,
        @NotNull MinecartHopper minecart,
        @NotNull BlockPos targetPos,
        @NotNull Direction insertSide,
        boolean woolOnly
    ) {
        // 1. Check colored wool counter first when hopperCounters is enabled
        if (HopperCountersServerRules.hopperCounters) {
            DyeColor woolColor = HopperCounterManager.getWoolColor(level.getBlockState(targetPos));
            if (woolColor != null) {
                return this.pushIntoWoolCounter(level, minecart, woolColor);
            }
        }
        if (woolOnly) {
            return false;
        }

        // 2. Check vanilla Container at targetPos
        Container container = HopperBlockEntity.getContainerAt(level, targetPos);
        if (container != null) {
            return this.pushIntoVanillaContainer(minecart, container, insertSide);
        }

        // 3. Check NeoForge Item Capability (ResourceHandler<ItemResource>)
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, targetPos, insertSide);
        if (handler != null) {
            return this.pushIntoResourceHandler(minecart, handler);
        }

        return false;
    }

    private boolean pushIntoWoolCounter(
        @NotNull ServerLevel level,
        @NotNull MinecartHopper minecart,
        @NotNull DyeColor woolColor
    ) {
        boolean unlimited = HopperCountersServerRules.hopperCountersUnlimitedSpeed;
        boolean noCost = HopperCountersServerRules.hopperNoItemCost;
        boolean movedAny = false;

        for (int slot = 0; slot < minecart.getContainerSize(); slot++) {
            ItemStack stack = minecart.getItem(slot);
            if (stack.isEmpty()) continue;

            if (unlimited) {
                HopperCounterManager.getInstance().record(level.getServer(), woolColor, stack);
                if (!noCost) {
                    minecart.setItem(slot, ItemStack.EMPTY);
                }
                movedAny = true;
            } else {
                HopperCounterManager.getInstance().record(level.getServer(), woolColor, stack.getItem(), 1L);
                if (!noCost) {
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        minecart.setItem(slot, ItemStack.EMPTY);
                    }
                }
                minecart.setChanged();
                return true;
            }
        }
        if (movedAny) {
            minecart.setChanged();
        }
        return movedAny;
    }

    private boolean pushIntoVanillaContainer(
        @NotNull MinecartHopper minecart,
        @NotNull Container target,
        @NotNull Direction insertSide
    ) {
        boolean noCost = HopperCountersServerRules.hopperNoItemCost;
        for (int slot = 0; slot < minecart.getContainerSize(); slot++) {
            ItemStack stack = minecart.getItem(slot);
            if (stack.isEmpty()) continue;

            ItemStack single = stack.copyWithCount(1);
            ItemStack remainder = HopperBlockEntity.addItem(minecart, target, single, insertSide);
            if (remainder.isEmpty()) {
                if (!noCost) {
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        minecart.setItem(slot, ItemStack.EMPTY);
                    }
                }
                minecart.setChanged();
                target.setChanged();
                return true;
            }
        }
        return false;
    }

    private boolean pushIntoResourceHandler(
        @NotNull MinecartHopper minecart,
        @NotNull ResourceHandler<ItemResource> handler
    ) {
        boolean noCost = HopperCountersServerRules.hopperNoItemCost;
        for (int slot = 0; slot < minecart.getContainerSize(); slot++) {
            ItemStack stack = minecart.getItem(slot);
            if (stack.isEmpty()) continue;

            ItemResource resource = ItemResource.of(stack);
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = handler.insert(resource, 1, tx);
                if (inserted > 0) {
                    tx.commit();
                    if (!noCost) {
                        stack.shrink(inserted);
                        if (stack.isEmpty()) {
                            minecart.setItem(slot, ItemStack.EMPTY);
                        }
                    }
                    minecart.setChanged();
                    return true;
                }
            }
        }
        return false;
    }
}
