package systems.alkaline.weirdequipment.neoforge;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import systems.alkaline.weirdequipment.item.ReusableBucketItem;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentItems;

import java.util.Objects;

/** Lets other mods' machines and pipes move fluid in and out of a reusable bucket, through NeoForge's fluid capability. */
final class ReusableBucketFluidHandler implements ResourceHandler<FluidResource> {
    private static final int BUCKET_VOLUME = 1000;

    private final ItemAccess access;
    private final ReusableBucketItem bucket;

    private ReusableBucketFluidHandler(ItemAccess access, ReusableBucketItem bucket) {
        this.access = access;
        this.bucket = bucket;
    }

    static void register(RegisterCapabilitiesEvent event) {
        for (ReusableBucketItem bucket : WeirdEquipmentItems.reusableBuckets()) {
            event.registerItem(Capabilities.Fluid.ITEM, (stack, access) -> new ReusableBucketFluidHandler(access, bucket), bucket);
        }
    }

    /** The bucket currently being accessed, or empty if it was swapped for something else. */
    private ItemStack stack() {
        ItemResource resource = access.getResource();
        return resource.is(bucket) ? resource.toStack() : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        Objects.checkIndex(index, size());
        return stack().isEmpty() ? FluidResource.EMPTY : FluidResource.of(bucket.getContent());
    }

    @Override
    public long getAmountAsLong(int index) {
        Objects.checkIndex(index, size());
        ItemStack stack = stack();
        return stack.isEmpty() ? 0 : (long) bucket.bucketsAvailable(stack) * BUCKET_VOLUME;
    }

    /** An empty resource asks for the capacity in general, not for a particular fluid. */
    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        ItemStack stack = stack();
        if (stack.isEmpty() || (!resource.isEmpty() && !isValid(index, resource))) return 0;
        return (long) (bucket.bucketsAvailable(stack) + bucket.bucketsMissing(stack)) * BUCKET_VOLUME;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        Objects.checkIndex(index, size());
        return resource.equals(FluidResource.of(bucket.getContent()));
    }

    /** Only whole buckets go in, since that's all the item can track. */
    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, size());
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        ItemStack stack = stack();
        if (stack.isEmpty() || !isValid(index, resource)) return 0;

        int buckets = Math.min(amount / BUCKET_VOLUME, bucket.bucketsMissing(stack));
        if (buckets <= 0) return 0;
        return access.exchange(ItemResource.of(bucket.afterFill(stack, buckets)), 1, transaction) == 1
                ? buckets * BUCKET_VOLUME : 0;
    }

    /** Only whole buckets come out, since that's all the item can track. */
    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, size());
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        ItemStack stack = stack();
        if (stack.isEmpty() || !isValid(index, resource)) return 0;

        int buckets = Math.min(amount / BUCKET_VOLUME, bucket.bucketsAvailable(stack));
        if (buckets <= 0) return 0;

        ItemStack after = bucket.afterUse(stack, buckets);
        if (ItemStack.isSameItemSameComponents(after, stack)) return buckets * BUCKET_VOLUME;
        int changed = after.isEmpty()
                ? access.extract(access.getResource(), 1, transaction)
                : access.exchange(ItemResource.of(after), 1, transaction);
        return changed == 1 ? buckets * BUCKET_VOLUME : 0;
    }
}
