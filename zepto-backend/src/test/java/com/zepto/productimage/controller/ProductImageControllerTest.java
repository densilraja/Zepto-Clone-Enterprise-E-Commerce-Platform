package com.zepto.productimage.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.productimage.service.ProductImageService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Fixtures;
import com.zepto.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice of {@link ProductImageController}. */
@ControllerTest(ProductImageController.class)
class ProductImageControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private ProductImageService service;

  @Test
  void uploadAndDelete() throws Exception {
    given(service.upload(any(), eq(11L), any())).willReturn(Fixtures.image());
    mvc.perform(
            multipart("/api/v1/manage/products/11/images")
                .file(new MockMultipartFile("file", "a.png", "image/png", new byte[] {1, 2}))
                .with(as(UserRole.VENDOR)))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://cdn/x.png"));
    mvc.perform(multipart("/api/v1/manage/products/11/images").with(as(UserRole.VENDOR)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("MISSING_PARAMETER"));
    mvc.perform(delete("/api/v1/manage/products/11/images/13").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    verify(service).delete(any(), eq(11L), eq(13L));
  }
}
