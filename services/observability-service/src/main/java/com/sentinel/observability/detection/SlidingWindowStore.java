package com.sentinel.observability.detection;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SlidingWindowStore {

    private static final int MAX_SAMPLES_PER_SERIES = 200;

    public record Sample(Instant timestamp, double value, boolean error) {}

    private final ConcurrentHashMap<String, Deque<Sample>> series = new ConcurrentHashMap<>();

    public void record(String serviceName, String metricName, Instant ts, double value, boolean error) {
        String key = serviceName + "::" + metricName;
        Deque<Sample> deque = series.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            deque.addLast(new Sample(ts != null ? ts : Instant.now(), value, error));
            while (deque.size() > MAX_SAMPLES_PER_SERIES) {
                deque.removeFirst();
            }
        }
    }

    public List<Sample> getWindow(String serviceName, String metricName, Instant since) {
        String key = serviceName + "::" + metricName;
        Deque<Sample> deque = series.get(key);
        if (deque == null) {
            return List.of();
        }
        synchronized (deque) {
            return deque.stream().filter(s -> !s.timestamp().isBefore(since)).toList();
        }
    }

    public void clear() {
        series.clear();
    }
}
