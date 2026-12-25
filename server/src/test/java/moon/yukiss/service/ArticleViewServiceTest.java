package moon.yukiss.service;

import moon.yukiss.mapper.ArticleMapper;
import moon.yukiss.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ArticleViewServiceTest {
    private static final String BROWSER = "Mozilla/5.0 (iPhone; CPU iPhone OS 19_0 like Mac OS X) Safari/605.1";

    private ArticleMapper articleMapper;
    private MutableClock clock;
    private ArticleViewService viewService;

    @BeforeEach
    void setUp() {
        articleMapper = mock(ArticleMapper.class);
        clock = new MutableClock(Instant.parse("2026-12-25T00:00:00Z"));
        viewService = new ArticleViewService(articleMapper, clock);
    }

    @Test
    void viewsAreBufferedUntilFlush() {
        viewService.record(12, "1.1.1.1", BROWSER);
        viewService.record(12, "2.2.2.2", BROWSER);
        viewService.record(30, "1.1.1.1", BROWSER);

        assertEquals(2, viewService.pendingCount(12));
        verify(articleMapper, never()).addViewCount(anyInt(), anyLong());

        viewService.flush();

        verify(articleMapper).addViewCount(12, 2);
        verify(articleMapper).addViewCount(30, 1);
        assertEquals(0, viewService.pendingCount(12));
    }

    @Test
    void repeatedVisitsCountOnceUntilHalfAnHourHasPassed() {
        assertTrue(viewService.record(12, "1.1.1.1", BROWSER));
        clock.advance(ArticleViewService.REPEAT_INTERVAL.minusSeconds(1));
        assertFalse(viewService.record(12, "1.1.1.1", BROWSER));
        clock.advance(Duration.ofSeconds(1));
        assertTrue(viewService.record(12, "1.1.1.1", BROWSER));

        assertEquals(2, viewService.pendingCount(12));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Mozilla/5.0 (compatible; Baiduspider/2.0)", "curl/8.7.1", "python-requests/2.32", "Googlebot/2.1"})
    void programsAreNotCounted(String userAgent) {
        assertFalse(viewService.record(12, "1.1.1.1", userAgent));
        assertEquals(0, viewService.pendingCount(12));
    }

    @Test
    void flushWithoutNewViewsWritesNothing() {
        viewService.record(12, "1.1.1.1", BROWSER);
        viewService.flush();
        viewService.flush();

        verify(articleMapper, times(1)).addViewCount(12, 1);
    }

    @Test
    void failedWriteKeepsCountForNextFlush() {
        doThrow(new RuntimeException("db down")).when(articleMapper).addViewCount(12, 1);
        viewService.record(12, "1.1.1.1", BROWSER);

        viewService.flush();

        assertEquals(1, viewService.pendingCount(12));
    }
}
