package org.example.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class SpaCsrfTokenRequestHandlerTest {
    private final SpaCsrfTokenRequestHandler handler = new SpaCsrfTokenRequestHandler();
    private final CsrfToken token = new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "raw-token");

    @Test
    void shouldLoadDeferredTokenAndExposeMaskedAttribute() {
        var request = new MockHttpServletRequest();
        var loaded = new AtomicBoolean();

        handler.handle(request, new MockHttpServletResponse(), () -> {
            loaded.set(true);
            return token;
        });

        assertThat(loaded.get()).isTrue();
        CsrfToken attribute = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        assertThat(attribute.getToken()).isNotBlank().isNotEqualTo(token.getToken());
    }

    @Test
    void shouldResolvePlainHeaderInsteadOfMaskedParameter() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-XSRF-TOKEN", token.getToken());
        request.setParameter("_csrf", "invalid-masked-value");

        assertThat(handler.resolveCsrfTokenValue(request, token)).isEqualTo(token.getToken());
    }

    @Test
    void shouldDecodeMaskedParameterWhenHeaderIsAbsent() {
        var request = new MockHttpServletRequest();
        handler.handle(request, new MockHttpServletResponse(), () -> token);
        CsrfToken attribute = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        request.setParameter("_csrf", attribute.getToken());

        assertThat(handler.resolveCsrfTokenValue(request, token)).isEqualTo(token.getToken());
    }
}
