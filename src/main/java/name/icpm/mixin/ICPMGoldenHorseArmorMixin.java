package name.icpm.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 ItemHorseArmor.java:16-34 getProtection()：gold=3、iron=5。
 * 1.21.11 ArmorMaterials.IRON 的 BODY 防御恰为 5（无需改动），
 * 但 ArmorMaterials.GOLD 的 BODY 防御为 7，需按 R196 修正为 3。
 * 仅替换 Item.Properties.horseArmor 使用的属性修饰，EQUIPPABLE 等其余组件原样保留。
 */
@Mixin(Item.Properties.class)
public class ICPMGoldenHorseArmorMixin {

    @WrapOperation(
            method = "horseArmor",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/equipment/ArmorMaterial;createAttributes(Lnet/minecraft/world/item/equipment/ArmorType;)Lnet/minecraft/world/item/component/ItemAttributeModifiers;")
    )
    private ItemAttributeModifiers icpm$r196GoldHorseArmorProtection(ArmorMaterial material, ArmorType type,
                                                                      Operation<ItemAttributeModifiers> original) {
        ItemAttributeModifiers mods = original.call(material, type);
        if (material != ArmorMaterials.GOLD || type != ArmorType.BODY) {
            return mods;
        }
        Holder<Attribute> armor = Attributes.ARMOR;
        return ItemAttributeModifiers.builder()
                .add(armor, new AttributeModifier(
                                Identifier.fromNamespaceAndPath("icpm", "horse_armor_protection"),
                                3.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.BODY)
                .build();
    }
}
