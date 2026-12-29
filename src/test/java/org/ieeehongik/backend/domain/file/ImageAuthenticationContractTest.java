package org.ieeehongik.backend.domain.file;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.ieeehongik.backend.domain.file.controller.ImageUploadController;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servletapi.SecurityContextHolderAwareRequestWrapper;

class ImageAuthenticationContractTest {
  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void standardSecurityRoleMappingProvidesStableAccountId() {
    for (String role : new String[] {"ROLE_ADMIN", "ROLE_REPORTER"}) {
      var service = mock(ImageUploadService.class);
      var controller = new ImageUploadController(service, mock(ImageCompletionService.class));
      SecurityContextHolder.getContext()
          .setAuthentication(
              UsernamePasswordAuthenticationToken.authenticated(
                  "42", "unused", AuthorityUtils.createAuthorityList(role)));
      var servlet =
          new SecurityContextHolderAwareRequestWrapper(new MockHttpServletRequest(), "ROLE_");
      var request = new ImageUploadUrlRequest("image/png", 100L);
      assertTrue(controller.createUploadUrl(servlet, request).getBody().success());
      verify(service).createUploadUrl(request, "42");
    }
  }

  @Test
  void ordinaryAndAnonymousSecurityContextsCannotSign() {
    var service = mock(ImageUploadService.class);
    var controller = new ImageUploadController(service, mock(ImageCompletionService.class));
    var request = new ImageUploadUrlRequest("image/png", 100L);
    var servlet =
        new SecurityContextHolderAwareRequestWrapper(new MockHttpServletRequest(), "ROLE_");
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                "42", "unused", AuthorityUtils.createAuthorityList("ROLE_USER")));
    assertEquals(
        403,
        assertThrows(FileException.class, () -> controller.createUploadUrl(servlet, request))
            .getErrorCode()
            .getStatus()
            .value());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new AnonymousAuthenticationToken(
                "test-key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
    assertEquals(
        401,
        assertThrows(FileException.class, () -> controller.createUploadUrl(servlet, request))
            .getErrorCode()
            .getStatus()
            .value());
    verifyNoInteractions(service);
  }
}
