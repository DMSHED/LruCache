import java.util.LinkedHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class LruCache<K,V> {

    private final int maxSize;
    private final long ttlMillis;
    private final ReadWriteLock rw = new ReentrantReadWriteLock();
    private final LinkedHashMap<K,Entry<V>> map = new LinkedHashMap<>(16, 0.75f, true);

    public LruCache(int maxSize, long ttlMillis) {
        if (maxSize <= 0 || ttlMillis <= 0) {
            throw new IllegalArgumentException();
        }
        this.maxSize = maxSize;
        this.ttlMillis = ttlMillis;
    }

    public V get(K key) {
        long now = System.currentTimeMillis();
        rw.writeLock().lock();
        try {
            Entry<V> entry = map.get(key);
            if (entry == null) return null;
            if (entry.isExpired(now)) {
                map.remove(key);
                return null;
            }
            return entry.value;
        } finally {
            rw.writeLock().unlock();
        }
    }

    public void put(K key, V value) {
        long now = System.currentTimeMillis();
        rw.writeLock().lock();
        try {
            evictExpired(now);
            map.put(key, new Entry<>(value, now + ttlMillis));
            evictLRUUntilUnderMaxSize();
        } finally {
            rw.writeLock().unlock();
        }
    }

    // TODO:  Первый элемент в LinkedHashMap с accessOrder = true — это наименее недавно использованный (LRU) — то есть правильный кандидат для вытеснения
    private void evictLRUUntilUnderMaxSize() {
        while (map.size() > maxSize) {
            map.remove(map.keySet().iterator().next());
        }
    }

    private void evictExpired(long now) {
        map.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private static final class Entry<V> {
        final V value;
        final long expireAt;

        private Entry(V value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
        }

        boolean isExpired(long now) {
            return expireAt <= now;
        }
    }
}
