package dev.tauri.jsgatlantis.common.util;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CachedSupplier<T> implements Supplier<T> {
    @Nullable
    protected T cachedValue;
    protected Supplier<T> supplier;

    public CachedSupplier(Supplier<T> supplier) {
        this.supplier = supplier;
    }

    @Override
    public T get() {
        if (cachedValue == null) cachedValue = supplier.get();
        return cachedValue;
    }
}
