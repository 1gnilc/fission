package com.gnilc.fission.content.support;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.image.service.ImageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContentBodyHtmlProcessorTest {
    private ImageService imageService;
    private ContentBodyHtmlProcessor processor;

    @BeforeEach
    void setUp() {
        imageService = mock(ImageService.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        processor = new ContentBodyHtmlProcessor(imageService, messages);
    }

    @Test
    void acceptsConfiguredTiptapFormattingWithoutChangingTheInput() {
        String html = """
                <h2 style="text-align: center">Heading</h2><p><span style="color: #123abc; font-size: 22px"><strong>Body</strong></span> <mark style="background-color: hsl(42 84% 61% / 0.45)" data-color="hsl(42 84% 61% / 0.45)">Highlight</mark> <a href="http://example.com/path" target="_blank" rel="noopener noreferrer nofollow">link</a></p><ul><li>Item</li></ul><pre><code class="language-javascript">const answer = 42;</code></pre>
                """.strip();

        assertThatCode(() -> processor.validate(html)).doesNotThrowAnyException();
        assertThat(html).contains(
                "text-align: center",
                "color: #123abc; font-size: 22px",
                "hsl(42 84% 61% / 0.45)");
    }

    @Test
    void acceptsReadyManagedImageKeysAndDerivesPresentationUrl() {
        String objectKey = "images/2026/08/14/body.png";
        when(imageService.isReady(objectKey)).thenReturn(true);
        when(imageService.getUrl(objectKey)).thenReturn("https://images.example.test/" + objectKey);
        String html = "<p>Body</p><img data-object-key=\"" + objectKey + "\">";

        processor.validate(html);

        assertThat(processor.present(html)).isEqualTo(
                "<p>Body</p><img data-object-key=\"" + objectKey
                        + "\" src=\"https://images.example.test/" + objectKey + "\">");
    }

    @Test
    void rejectsWhitespaceOnlyBodyContent() {
        assertThatThrownBy(() -> processor.validate(" \t\n "))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("system.content.body.required");
    }

    @Test
    void rejectsMarkupWithoutVisibleTextOrManagedImages() {
        assertThatThrownBy(() -> processor.validate("<p><br></p><span>&nbsp;</span>"))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("system.content.body.required");
    }

    @Test
    void acceptsAReadyManagedImageWithoutText() {
        String objectKey = "images/2026/08/21/about-us.png";
        when(imageService.isReady(objectKey)).thenReturn(true);

        assertThatCode(() -> processor.validate(
                "<img data-object-key=\"" + objectKey + "\">"))
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsExternalImagesAndValidNumericDimensionsWithoutRewritingTheirSource() {
        String html = """
                <img src="https://cdn.example.test/editorial/image.png?size=small" width="320" height="180" alt="Editorial">
                """.strip();

        assertThatCode(() -> processor.validate(html)).doesNotThrowAnyException();
        assertThat(processor.present(html)).isEqualTo(html);
    }

    @Test
    void rejectsActiveContentUnsafeUrlsAndUnmanagedImages() {
        assertInvalid("<p>Body</p><script>alert(1)</script>");
        assertInvalid("<p><a href=\"javascript:alert(1)\">link</a></p>");
        assertInvalid("<p style=\"background-image:url(https://example.com/x)\">Body</p>");
        assertInvalid("<p><span style=\"color: hsl(var(--foreground))\">Body</span></p>");
        assertInvalid("<img src=\"javascript:alert(1)\">");
        assertInvalid("<img src=\"https://example.com/image.png\" width=\"0\">");
        assertInvalid("<img src=\"https://example.com/image.png\" data-object-key=\"images/body.png\">");
        assertInvalid("<img data-object-key=\"images/missing.png\">");
    }

    private void assertInvalid(String html) {
        assertThatThrownBy(() -> processor.validate(html))
                .isInstanceOf(InvalidArgumentException.class);
    }
}
