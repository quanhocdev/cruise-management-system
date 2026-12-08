package com.project.tour.service.helper.redis;

import java.util.Collections;
import java.util.UUID;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class TourRedisServiceImpl implements TourRedisService {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> reserveScript;

    public TourRedisServiceImpl(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;

        this.reserveScript = new DefaultRedisScript<>();
        this.reserveScript.setLocation(new ClassPathResource("redis/reserve_rooms.lua"));
        this.reserveScript.setResultType(Long.class);
    }

    @Override
    public void savePackageAvailableRooms(UUID tourPackageId, Integer totalRooms) {
        String key = "tour:package:" + tourPackageId + ":available_rooms";
        redisTemplate.opsForValue().set(key, String.valueOf(totalRooms != null ? totalRooms : 0));
    }

    @Override
    public Long getPackageAvailableRooms(UUID tourPackageId) {
        String key = "tour:package:" + tourPackageId + ":available_rooms";
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.valueOf(value) : null;
    }

    @Override
    public void deletePackageAvailableRooms(UUID tourPackageId) {
        String key = "tour:package:" + tourPackageId + ":available_rooms";
        redisTemplate.delete(key);
    }

    @Override
    public Long reservePackageRooms(UUID tourPackageId, int requestedRooms) {
        String key = "tour:package:" + tourPackageId + ":available_rooms";
        return redisTemplate.execute(
                reserveScript,
                Collections.singletonList(key),
                String.valueOf(requestedRooms));
    }
}