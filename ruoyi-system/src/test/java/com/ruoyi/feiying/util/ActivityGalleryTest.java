package com.ruoyi.feiying.util;

import java.util.*;
import java.sql.*;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.vo.AppActivityVo;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActivityGalleryTest {
    @Test void preservesOrderAndCoverAndSupportsClearAndOmittedField() {
        FyActivity activity = new FyActivity();
        activity.setImage("/static/images/cover.jpg");
        activity.setGalleryImages(Arrays.asList(" /static/images/second.jpg ", "/static/images/third.jpg", "/static/images/second.jpg"));
        new BusinessValidator().validate(activity, false);
        assertEquals(Arrays.asList("/static/images/second.jpg", "/static/images/third.jpg"), activity.getGalleryImages());
        assertEquals(activity.getGalleryImages(), AppActivityVo.from(activity, false).getGalleryImages());
        assertEquals("/static/images/cover.jpg", activity.getImage());
        activity.setGalleryImages(Collections.emptyList());
        new BusinessValidator().validate(activity, false);
        assertTrue(activity.getGalleryImages().isEmpty());
        activity.setGalleryImages(null);
        new BusinessValidator().validate(activity, false);
        assertNull(activity.getGalleryImages());
    }
    @Test void rejectsExcessImagesAndUnsafeOrEmptyPaths() {
        FyActivity activity = new FyActivity();
        for (List<String> paths : Arrays.asList(Collections.nCopies(9, "/static/a.jpg"), Arrays.asList("javascript:alert(1)"), Arrays.asList(""), Arrays.asList((String) null))) {
            activity.setGalleryImages(paths);
            assertThrows(ServiceException.class, () -> new BusinessValidator().validate(activity, false));
        }
    }
    @Test void databaseJsonRoundTripPreservesCommasAndNonAscii() throws Exception {
        List<String> paths = Arrays.asList("/profile/upload/2026/09/19/路线,车队.jpg", "https://example.com/photo.jpg?a=1,2");
        ImageListTypeHandler handler = new ImageListTypeHandler();
        PreparedStatement statement = mock(PreparedStatement.class);
        handler.setNonNullParameter(statement, 1, paths, org.apache.ibatis.type.JdbcType.LONGVARCHAR);
        org.mockito.ArgumentCaptor<String> json = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(statement).setString(eq(1), json.capture());
        ResultSet result = mock(ResultSet.class);
        when(result.getString("gallery_images")).thenReturn(json.getValue());
        assertEquals(paths, handler.getNullableResult(result, "gallery_images"));
        when(result.getString("gallery_images")).thenReturn(null);
        assertTrue(handler.getNullableResult(result, "gallery_images").isEmpty());
    }
}
