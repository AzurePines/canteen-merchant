package com.canteen.controller.admin;

import com.canteen.result.Result;
import com.canteen.utils.AliOssUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommonControllerTest {

    @Mock
    private AliOssUtil aliOssUtil;

    private CommonController commonController;

    @BeforeEach
    void setUp() {
        commonController = new CommonController();
        ReflectionTestUtils.setField(commonController, "aliOssUtil", aliOssUtil);
    }

    @Test
    void upload_shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", new byte[0]);

        Result<String> result = commonController.upload(file);

        assertEquals(0, result.getCode());
        assertEquals("上传文件不能为空", result.getMsg());
    }

    @Test
    void upload_shouldRejectFileNameWithoutExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar", "image/png", "img".getBytes());

        Result<String> result = commonController.upload(file);

        assertEquals(0, result.getCode());
        assertTrue(result.getMsg().contains("后缀"));
    }

    @Test
    void upload_shouldRejectUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "note.txt", "text/plain", "text".getBytes());

        Result<String> result = commonController.upload(file);

        assertEquals(0, result.getCode());
        assertTrue(result.getMsg().contains("仅支持"));
    }

    @Test
    void upload_shouldGenerateObjectNameWithLowerCaseExtension() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "AVATAR.PNG", "image/png", "img".getBytes());
        when(aliOssUtil.upload(any(byte[].class), anyString())).thenReturn("https://bucket.example.com/xxx.png");

        Result<String> result = commonController.upload(file);

        assertEquals(1, result.getCode());
        assertEquals("https://bucket.example.com/xxx.png", result.getData());
        verify(aliOssUtil).upload(any(byte[].class), endsWith(".png"));
    }
}
