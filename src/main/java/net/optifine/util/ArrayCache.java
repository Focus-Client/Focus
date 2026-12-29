package net.optifine.util;

import java.util.ArrayDeque;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

// reuses arrays instead of allocating new ones, takes a constructor (int[]::new) instead of an element class
// so it doesn't need Array.newInstance / Array.getLength
public class ArrayCache<T>
{
    private final IntFunction<T> factory;
    private final ToIntFunction<T> length;
    private final int maxCacheSize;
    private final ArrayDeque<T> cache = new ArrayDeque<>();

    public ArrayCache(IntFunction<T> factory, ToIntFunction<T> length, int maxCacheSize)
    {
        this.factory = factory;
        this.length = length;
        this.maxCacheSize = maxCacheSize;
    }

    public synchronized T allocate(int size)
    {
        T array = this.cache.pollLast();

        if (array == null || this.length.applyAsInt(array) < size)
        {
            array = this.factory.apply(size);
        }

        return array;
    }

    public synchronized void free(T array)
    {
        if (array != null && this.cache.size() < this.maxCacheSize)
        {
            this.cache.add(array);
        }
    }
}
