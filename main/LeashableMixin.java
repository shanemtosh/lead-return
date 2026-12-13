package local.leadreturn.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Leashable.class)
public interface LeashableMixin {
    // Vanilla already cleared the leash on the entity. Its method-local LeashData
    // still identifies the old holder. Nothing persists between detachments.
    @WrapOperation(
        method = "dropLeash(Lnet/minecraft/world/entity/Entity;ZZ)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;spawnAtLocation("
             + "Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)"
             + "Lnet/minecraft/world/entity/item/ItemEntity;"),
        require = 1, allow = 1
    )
    private static ItemEntity leadreturn$handleDrop(Entity source, ServerLevel level, ItemLike item,
            Operation<ItemEntity> original, @Local Leashable.LeashData oldLeash) {
        if (item == Items.LEAD && oldLeash.leashHolder instanceof ServerPlayer holder
                && holder.level() == level && holder.canInteractWithLevel()
                && !holder.hasDisconnected() && holder.connection != null
                && holder.connection.isAcceptingMessages()
                && !holder.isSpectator() && !holder.hasInfiniteMaterials()) {
            ItemStack lead = new ItemStack(Items.LEAD);
            holder.getInventory().add(lead);
            // Vanilla's add mutates the input to the remainder. It is a single
            // survival item, so it was either fully accepted or not moved at all.
            if (lead.isEmpty()) return null;
        }
        return original.call(source, level, item);
    }
}
