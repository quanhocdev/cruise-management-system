package com.project.booking.service.redis;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
public class TourRedisServiceImpl implements TourRedisService {

        private final StringRedisTemplate redisTemplate;
        private final DefaultRedisScript<Long> reserveScript;
        private final DefaultRedisScript<Long> releaseScript;

        public TourRedisServiceImpl(StringRedisTemplate redisTemplate) {
                this.redisTemplate = redisTemplate;

                this.reserveScript = new DefaultRedisScript<>();
                this.reserveScript.setLocation(new ClassPathResource("redis/reserve_rooms.lua"));
                this.reserveScript.setResultType(Long.class);

                this.releaseScript = new DefaultRedisScript<>();
                this.releaseScript.setLocation(new ClassPathResource("redis/release_rooms.lua"));
                this.releaseScript.setResultType(Long.class);
        }

        @Override
        public Long reservePackageRooms(UUID tourPackageId, int requestedRooms) {
                String key = "tour:package:" + tourPackageId + ":available_rooms";

                return redisTemplate.execute(
                                reserveScript,
                                Collections.singletonList(key),
                                String.valueOf(requestedRooms));
        }

        @Override
        public Long releasePackageRooms(
                        UUID tourPackageId,
                        int releasedRooms,
                        UUID refundRequestId) {

                String inventoryKey = "tour:package:" + tourPackageId + ":available_rooms";
                String idempotencyKey = "tour:refund:" + refundRequestId + ":inventory_released";

                return redisTemplate.execute(
                                releaseScript,
                                java.util.Arrays.asList(inventoryKey, idempotencyKey),
                                String.valueOf(releasedRooms));
        }
}