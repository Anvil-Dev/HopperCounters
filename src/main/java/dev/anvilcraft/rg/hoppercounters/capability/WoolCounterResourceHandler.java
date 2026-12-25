package dev.anvilcraft.rg.hoppercounters.capability;

import dev.anvilcraft.rg.hoppercounters.HopperCountersServerRules;
import dev.anvilcraft.rg.hoppercounters.counter.HopperCounterManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * NeoForge Transfer API {@link ResourceHandler} attached to all 16 wool blocks via
 * {@code Capabilities.Item.BLOCK}. Allows both vanilla hoppers and modded pipes/conduits
 * to insert items into wool counters cleanly while honoring transactional simulation.
 */
public final class WoolCounterResourceHandler implements ResourceHandler<ItemResource> {
    private final MinecraftServer server;
    private final DyeColor color;
    private List<PendingEntry> pending = new ArrayList<>();

    private final SnapshotJournal<List<PendingEntry>> journal = new SnapshotJournal<>() {
        @Override
        protected List<PendingEntry> createSnapshot() {
            return new ArrayList<>(WoolCounterResourceHandler.this.pending);
        }

        @Override
        protected void revertToSnapshot(List<PendingEntry> snapshot) {
            WoolCounterResourceHandler.this.pending = snapshot;
        }

        @Override
        protected void onRootCommit(List<PendingEntry> originalState) {
            List<PendingEntry> committed = WoolCounterResourceHandler.this.pending;
            WoolCounterResourceHandler.this.pending = new ArrayList<>();
            HopperCounterManager manager = HopperCounterManager.getInstance();
            for (PendingEntry entry : committed) {
                manager.record(WoolCounterResourceHandler.this.server, WoolCounterResourceHandler.this.color, entry.item(), entry.count());
            }
        }
    };

    public WoolCounterResourceHandler(@NotNull MinecraftServer server, @NotNull DyeColor color) {
        this.server = server;
        this.color = color;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return 0L;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return HopperCountersServerRules.hopperCounters ? Long.MAX_VALUE : 0L;
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return HopperCountersServerRules.hopperCounters && !resource.isEmpty();
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (!HopperCountersServerRules.hopperCounters || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        this.pending.add(new PendingEntry(resource.getItem(), amount));
        return amount;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return 0;
    }

    private record PendingEntry(Item item, int count) {
    }
}
