package net.yyasso.hurl.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.yyasso.hurl.mace.HurlMaceItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Items.class)
public class MaceItemMixin {
    @Redirect(method = "<clinit>", at = @At(value = "NEW", target = "net/minecraft/world/item/MaceItem"))
    private static MaceItem modifyMace(Item.Properties properties) {
        return new HurlMaceItem(
                (new Item.Properties()).rarity(Rarity.EPIC).durability(500).component(DataComponents.TOOL, MaceItem.createToolProperties()).attributes(MaceItem.createAttributes())
        );
    }
}
