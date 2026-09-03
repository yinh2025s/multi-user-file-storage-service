package com.vtfilestorage.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitServiceTest {

    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final RateLimitService rateLimitService = new RateLimitService(redisTemplate);
    private final RateLimitProperties.Rule rule = new RateLimitProperties.Rule(2, Duration.ofMinutes(1));

    @Test
    void allowsRequestWithinLimit() {
        stubRedisCount(2L);

        assertThatCode(() -> rateLimitService.check("upload", UUID.randomUUID(), rule))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsRequestAboveLimit() {
        stubRedisCount(3L);

        assertThatThrownBy(() -> rateLimitService.check("upload", UUID.randomUUID(), rule))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessage("Too many upload requests. Please try again later.");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void stubRedisCount(Long count) {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenReturn(count);
    }
}
