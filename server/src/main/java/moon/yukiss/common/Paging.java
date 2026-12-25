package moon.yukiss.common;

import java.util.List;

/** 校验过的分页参数。 */
public record Paging(int page, int size) {
    private static final int MAX_PAGE_SIZE = 50;

    public static Paging of(Integer page, Integer pageSize, int defaultSize) {
        int normalizedPage = page == null ? 1 : page;
        int normalizedSize = pageSize == null ? defaultSize : pageSize;
        if (normalizedPage < 1) {
            throw new BusinessException("页码必须大于等于 1");
        }
        if (normalizedSize < 1 || normalizedSize > MAX_PAGE_SIZE) {
            throw new BusinessException("每页数量必须在 1 到 50 之间");
        }
        if ((long) (normalizedPage - 1) * normalizedSize > Integer.MAX_VALUE) {
            throw new BusinessException("页码过大");
        }
        return new Paging(normalizedPage, normalizedSize);
    }

    public int offset() {
        return (page - 1) * size;
    }

    public <T> PageResult<T> result(List<T> items, long total) {
        return PageResult.of(items, total, page, size);
    }
}
