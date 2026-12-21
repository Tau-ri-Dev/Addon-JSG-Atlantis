package dev.tauri.jsgatlantis.common.item;

import dev.tauri.jsgatlantis.client.renderer.item.LightPillarItemBEWLR;
import dev.tauri.jsgcore.client.renderer.AbstractItemBEWLR;
import dev.tauri.jsgcore.common.item.JSGBlockItem;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
public class LightPillarItem extends JSGBlockItem {
    public LightPillarItem(Block pBlock, Properties pProperties, @Nullable List<Supplier<RegistryObjectWrapper<CreativeModeTab>>> tabs) {
        super(pBlock, pProperties, tabs);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(AbstractItemBEWLR.create(LightPillarItemBEWLR::new));
    }
}
