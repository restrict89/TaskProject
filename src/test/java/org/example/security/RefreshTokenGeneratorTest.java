package org.example.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenGeneratorTest {
    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();

    @Test
    void generates32BytesAsUrlSafeBase64WithoutPadding() {
        String token = generator.generate();

        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        assertThat(Base64.getUrlDecoder().decode(token)).hasSize(32);
        assertThat(generator.generate()).isNotEqualTo(token);
    }

    @Test
    void hashesUsingSha256LowercaseHex() {
        assertThat(generator.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void hashesUtf8Text() {
        assertThat(generator.hash("é"))
                .isEqualTo("4a99557e4033c3539de2eb65472017cad5f9557f7a0625a09f1c3f6e2ba69c4c");
    }
}
