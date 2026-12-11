package com.mosaic.backend.common;

import java.util.List;

public final class PageUtil {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private PageUtil() {}

    // No page and no size means "give me everything", exactly as before
    public static <T> PageResult<T> paginate(List<T> all, Integer page, Integer size) {
        if (page == null && size == null) {
            return new PageResult<>(all, all.size());
        }
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 0 || s < 1 || s > MAX_SIZE) {
            throw new IllegalArgumentException("page must be 0 or more, and size between 1 and " + MAX_SIZE);
        }
        int from = (int) Math.min((long) p * s, all.size());
        int to = Math.min(from + s, all.size());
        return new PageResult<>(List.copyOf(all.subList(from, to)), all.size());
    }

    public static void checkSort(String sort, String dir) {
        if (sort != null && !sort.equalsIgnoreCase("name") && !sort.equalsIgnoreCase("created")) {
            throw new IllegalArgumentException("sort must be name or created");
        }
        if (dir != null && !dir.equalsIgnoreCase("asc") && !dir.equalsIgnoreCase("desc")) {
            throw new IllegalArgumentException("dir must be asc or desc");
        }
    }
}