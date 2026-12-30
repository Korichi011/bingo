package bingo;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Una casilla. id es el objeto, logro o mob; icon es el objeto que se muestra. */
public record Goal(Type type, String id, String icon) {
    public enum Type { ITEM, LOGRO, MOB }

    public static ItemStack stack(String itemId) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId)));
    }

    public Component nombre() {
        String path = Identifier.parse(id).getPath();
        return switch (type) {
            case ITEM -> Component.empty().append("Consigue: ").append(stack(id).getHoverName());
            case MOB -> Component.empty().append("Mata: ").append(Component.translatable("entity.minecraft." + path));
            case LOGRO -> Component.empty().append("Logro: ")
                    .append(Component.translatable("advancements." + path.replace('/', '.') + ".title"));
        };
    }

    public Component descripcion() {
        if (type != Type.LOGRO) return null;
        String path = Identifier.parse(id).getPath().replace('/', '.');
        return Component.translatable("advancements." + path + ".description");
    }

    /** Pone el texto visible del icono. */
    public static void renombrar(ItemStack s, Component c) {
        s.set(DataComponents.CUSTOM_NAME, c);
    }
}
