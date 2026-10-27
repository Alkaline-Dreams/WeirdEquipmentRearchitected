package systems.alkaline.weirdequipment.fabric;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.world.item.ItemStack;
import systems.alkaline.weirdequipment.item.ReusableBucketItem;

/** Lets other mods' machines and pipes move fluid in and out of a reusable bucket, through Fabric's transfer API. */
final class ReusableBucketFluidStorage implements SingleSlotStorage<FluidVariant> {
    private final ContainerItemContext context;
    private final ReusableBucketItem bucket;

    private ReusableBucketFluidStorage(ContainerItemContext context, ReusableBucketItem bucket) {
        this.context = context;
        this.bucket = bucket;
    }

    static void register(ReusableBucketItem bucket) {
        FluidStorage.combinedItemApiProvider(bucket).register(context -> new ReusableBucketFluidStorage(context, bucket));
    }

    /** The bucket currently in the context, or empty if it was swapped for something else. */
    private ItemStack stack() {
        ItemVariant variant = context.getItemVariant();
        return variant.getItem() == bucket ? variant.toStack() : ItemStack.EMPTY;
    }

    @Override
    public FluidVariant getResource() {
        return stack().isEmpty() ? FluidVariant.blank() : FluidVariant.of(bucket.getContent());
    }

    @Override
    public boolean isResourceBlank() {
        return stack().isEmpty();
    }

    @Override
    public long getAmount() {
        ItemStack stack = stack();
        return stack.isEmpty() ? 0 : bucket.bucketsAvailable(stack) * FluidConstants.BUCKET;
    }

    @Override
    public long getCapacity() {
        ItemStack stack = stack();
        return stack.isEmpty() ? 0 : (bucket.bucketsAvailable(stack) + bucket.bucketsMissing(stack)) * FluidConstants.BUCKET;
    }

    /** Only whole buckets go in, since that's all the item can track. */
    @Override
    public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        ItemStack stack = stack();
        if (stack.isEmpty() || !resource.equals(FluidVariant.of(bucket.getContent()))) return 0;

        int buckets = (int) Math.min(maxAmount / FluidConstants.BUCKET, bucket.bucketsMissing(stack));
        if (buckets <= 0) return 0;
        return context.exchange(ItemVariant.of(bucket.afterFill(stack, buckets)), 1, transaction) == 1
                ? buckets * FluidConstants.BUCKET : 0;
    }

    /** Only whole buckets come out, since that's all the item can track. */
    @Override
    public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        ItemStack stack = stack();
        if (stack.isEmpty() || !resource.equals(FluidVariant.of(bucket.getContent()))) return 0;

        int buckets = (int) Math.min(maxAmount / FluidConstants.BUCKET, bucket.bucketsAvailable(stack));
        if (buckets <= 0) return 0;

        ItemStack after = bucket.afterUse(stack, buckets);
        if (ItemStack.isSameItemSameComponents(after, stack)) return buckets * FluidConstants.BUCKET;
        long changed = after.isEmpty()
                ? context.extract(context.getItemVariant(), 1, transaction)
                : context.exchange(ItemVariant.of(after), 1, transaction);
        return changed == 1 ? buckets * FluidConstants.BUCKET : 0;
    }
}
