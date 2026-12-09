package com.syaru.crazycapacity.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.syaru.crazycapacity.AcoV5CapacityBridge;
import com.syaru.crazycapacity.CapacityMath;
import com.syaru.crazycapacity.ExactCpuCapacity;
import com.syaru.crazycapacity.ExactStorageProvider;
import com.syaru.crazycapacity.StorageCapacity;
import java.math.BigInteger;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCPUCluster.class, remap = false, priority = 1600)
public abstract class CpuCapacityMixin implements ExactCpuCapacity {

    @Shadow
    @Final
    private List<CraftingBlockEntity> blockEntities;

    @Shadow
    private long storage;

    @Unique
    private boolean ccb$containsCombiner;

    @Unique
    private BigInteger ccb$exactCapacity = BigInteger.ZERO;

    @Unique
    private String ccb$capacityLabel = "";

    @Inject(method = "addBlockEntity", at = @At("RETURN"))
    private void ccb$recordExactCapacity(final CraftingBlockEntity entity, final CallbackInfo ci) {
        this.ccb$containsCombiner |= entity instanceof ExactStorageProvider;
        if (!this.ccb$containsCombiner) {
            return;
        }
        BigInteger total = BigInteger.ZERO;
        for (final CraftingBlockEntity block : this.blockEntities) {
            total = total.add(StorageCapacity.exactContribution(block));
        }
        this.ccb$exactCapacity = total;
        this.storage = CapacityMath.longFacade(total);
        final String value = total.toString();
        this.ccb$capacityLabel = value.length() <= 16
                ? value + " B"
                : value.charAt(0) + "." + value.substring(1, 4) + " x 10^" + (value.length() - 1) + " B";
    }

    @Inject(method = "getAvailableStorage", at = @At("HEAD"), cancellable = true)
    private void ccb$exposeLongFacade(final CallbackInfoReturnable<Long> cir) {
        if (this.ccb$containsCombiner) {
            cir.setReturnValue(CapacityMath.longFacade(this.ccb$exactCapacity));
        }
    }

    @Inject(method = "submitJob", at = @At("HEAD"), cancellable = true)
    private void ccb$validateExactPlan(
            final IGrid grid,
            final ICraftingPlan plan,
            final IActionSource source,
            final ICraftingRequester requester,
            final CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (!this.ccb$containsCombiner) {
            return;
        }
        final var exact = AcoV5CapacityBridge.inspectPlan(plan);
        if (exact.isEmpty()) {
            return;
        }
        if (exact.get().simulation()) {
            cir.setReturnValue(CraftingSubmitResult.INCOMPLETE_PLAN);
        } else if (exact.get().exactBytes().compareTo(this.ccb$exactCapacity) > 0) {
            cir.setReturnValue(CraftingSubmitResult.CPU_TOO_SMALL);
        }
    }

    @Inject(method = "getName", at = @At("RETURN"), cancellable = true)
    private void ccb$showExactCapacity(final CallbackInfoReturnable<Component> cir) {
        if (!this.ccb$containsCombiner || this.ccb$exactCapacity.bitLength() <= 63
                || ModList.get().isLoaded("insaneae")) {
            return;
        }
        final Component name = cir.getReturnValue();
        final Component label = Component.literal(" [" + this.ccb$capacityLabel + "]").withStyle(ChatFormatting.GRAY);
        cir.setReturnValue(name == null ? label : name.copy().append(label));
    }

    @Override
    public BigInteger ccb$getExactStorageCapacity() {
        return this.ccb$containsCombiner ? this.ccb$exactCapacity : BigInteger.valueOf(Math.max(0L, this.storage));
    }
}
