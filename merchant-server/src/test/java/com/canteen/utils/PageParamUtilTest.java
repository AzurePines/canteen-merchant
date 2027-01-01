package com.canteen.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageParamUtilTest {

    @Test
    void normalizePage_shouldFallbackToDefaultWhenIllegal() {
        assertEquals(PageParamUtil.DEFAULT_PAGE, PageParamUtil.normalizePage(null));
        assertEquals(PageParamUtil.DEFAULT_PAGE, PageParamUtil.normalizePage(0));
        assertEquals(PageParamUtil.DEFAULT_PAGE, PageParamUtil.normalizePage(-3));
    }

    @Test
    void normalizePage_shouldKeepLegalValue() {
        assertEquals(1, PageParamUtil.normalizePage(1));
        assertEquals(25, PageParamUtil.normalizePage(25));
    }

    @Test
    void normalizePageSize_shouldFallbackToDefaultWhenIllegal() {
        assertEquals(PageParamUtil.DEFAULT_PAGE_SIZE, PageParamUtil.normalizePageSize(null));
        assertEquals(PageParamUtil.DEFAULT_PAGE_SIZE, PageParamUtil.normalizePageSize(0));
        assertEquals(PageParamUtil.DEFAULT_PAGE_SIZE, PageParamUtil.normalizePageSize(-1));
    }

    @Test
    void normalizePageSize_shouldCapAtMax() {
        assertEquals(PageParamUtil.MAX_PAGE_SIZE, PageParamUtil.normalizePageSize(101));
        assertEquals(PageParamUtil.MAX_PAGE_SIZE, PageParamUtil.normalizePageSize(10000));
    }

    @Test
    void normalizePageSize_shouldKeepLegalValue() {
        assertEquals(1, PageParamUtil.normalizePageSize(1));
        assertEquals(10, PageParamUtil.normalizePageSize(10));
        assertEquals(100, PageParamUtil.normalizePageSize(100));
    }
}
