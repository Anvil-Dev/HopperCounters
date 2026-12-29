package dev.anvilcraft.rg.hoppercounters.mixin;

import dev.anvilcraft.rg.hoppercounters.HopperCountersServerRules;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounterManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.List;

/**
 * Minimal single Mixin on {@link HopperBlockEntity} implementing:
 * - {@code hopperCounters} + {@code hopperCountersUnlimitedSpeed}
 * - {@code hopperNoItemCost}
 * - {@code hopperSuctionDisabled}
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {
    @Shadow
    private Direction facing;

    @Shadow
    public abstract void setCooldown(int cooldownTime);

    @Unique
    private static final ThreadLocal<ItemStack[]> HOPPER_COUNTERS_SNAPSHOT = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_COOLDOWN = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "ejectItems", at = @At("HEAD"), cancellable = true)
    private static void hopperCounters$onEjectItemsHead(
        Level level,
        BlockPos pos,
        HopperBlockEntity hopper,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // Clear any stale ThreadLocal state left by an exceptional prior invocation
        HOPPER_COUNTERS_SNAPSHOT.remove();
        SUPPRESS_NEXT_COOLDOWN.remove();

        // Fast-path colored wool counter
        if (HopperCountersServerRules.hopperCounters) {
            Direction dir = ((HopperBlockEntityMixin) (Object) hopper).facing;
            BlockPos targetPos = pos.relative(dir);
            DyeColor woolColor = HopperCounterManager.getWoolColor(serverLevel.getBlockState(targetPos));
            if (woolColor != null) {
                boolean unlimited = HopperCountersServerRules.hopperCountersUnlimitedSpeed;
                boolean noCost = HopperCountersServerRules.hopperNoItemCost;
                boolean movedAny = false;

                for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
                    ItemStack stack = hopper.getItem(slot);
                    if (stack.isEmpty()) continue;

                    if (unlimited) {
                        HopperCounterManager.getInstance().record(serverLevel.getServer(), woolColor, stack);
                        if (!noCost) {
                            hopper.setItem(slot, ItemStack.EMPTY);
                        }
                        movedAny = true;
                    } else {
                        HopperCounterManager.getInstance().record(serverLevel.getServer(), woolColor, stack.getItem(), 1L);
                        if (!noCost) {
                            hopper.removeItem(slot, 1);
                        }
                        hopper.setChanged();
                        cir.setReturnValue(true);
                        return;
                    }
                }

                if (movedAny) {
                    hopper.setChanged();
                    if (unlimited) {
                        SUPPRESS_NEXT_COOLDOWN.set(Boolean.TRUE);
                    }
                    cir.setReturnValue(true);
                } else {
                    cir.setReturnValue(false);
                }
                return;
            }
        }

        // Snapshot hopper inventory before vanilla ejection when hopperNoItemCost is active
        if (HopperCountersServerRules.hopperNoItemCost) {
            int size = hopper.getContainerSize();
            ItemStack[] snap = new ItemStack[size];
            for (int i = 0; i < size; i++) {
                snap[i] = hopper.getItem(i).copy();
            }
            HOPPER_COUNTERS_SNAPSHOT.set(snap);
        }
    }

    @Inject(method = "ejectItems", at = @At("RETURN"))
    private static void hopperCounters$onEjectItemsReturn(
        Level level,
        BlockPos pos,
        HopperBlockEntity hopper,
        CallbackInfoReturnable<Boolean> cir
    ) {
        ItemStack[] snap = HOPPER_COUNTERS_SNAPSHOT.get();
        if (snap != null) {
            try {
                if (Boolean.TRUE.equals(cir.getReturnValue())) {
                    for (int i = 0; i < snap.length && i < hopper.getContainerSize(); i++) {
                        hopper.setItem(i, snap[i]);
                    }
                }
            } finally {
                HOPPER_COUNTERS_SNAPSHOT.remove();
            }
        }
    }

    @Inject(method = "setCooldown", at = @At("HEAD"), cancellable = true)
    private void hopperCounters$suppressCooldownForUnlimited(int cooldownTime, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (cooldownTime > 0 && Boolean.TRUE.equals(SUPPRESS_NEXT_COOLDOWN.get())) {
            SUPPRESS_NEXT_COOLDOWN.remove();
            ci.cancel();
        }
    }

    @Inject(method = "getItemsAtAndAbove", at = @At("HEAD"), cancellable = true)
    private static void hopperCounters$disableSuction(
        Level level,
        Hopper hopper,
        CallbackInfoReturnable<List<ItemEntity>> cir
    ) {
        if (HopperCountersServerRules.hopperSuctionDisabled) {
            cir.setReturnValue(Collections.emptyList());
        }
    }
}
