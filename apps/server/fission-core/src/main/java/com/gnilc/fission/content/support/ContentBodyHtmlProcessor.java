package com.gnilc.fission.content.support;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.image.service.ImageService;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Comment;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates stored editorial HTML and derives Managed Image URLs for presentation. */
@Component
public class ContentBodyHtmlProcessor {
    private static final Set<String> ALLOWED_TAGS = Set.of(
            "p", "h1", "h2", "h3", "h4", "strong", "b", "em", "i",
            "s", "strike", "del", "u", "code", "pre", "blockquote",
            "ul", "ol", "li", "hr", "br", "a", "span", "mark", "img");
    private static final Set<String> TEXT_ALIGN_TAGS = Set.of("p", "h1", "h2", "h3", "h4");
    private static final Pattern COLOR_VALUE = Pattern.compile(
            "(?i)(#[0-9a-f]{3,8}|rgba?\\([0-9.,%\\s]+\\)|hsla?\\([0-9.,%/\\s]+\\)|[a-z]+)");
    private static final Pattern TEXT_ALIGN_VALUE = Pattern.compile("left|center|right|justify");
    private static final Pattern FONT_SIZE_VALUE = Pattern.compile("[1-9][0-9]{0,2}px");
    private static final Pattern IMAGE_DIMENSION_VALUE = Pattern.compile("[1-9][0-9]{0,4}");
    private static final Pattern CODE_LANGUAGE_CLASS = Pattern.compile(
            "language-[A-Za-z0-9][A-Za-z0-9_+.-]{0,63}");

    private final ImageService imageService;
    private final I18nMessageService i18nMessageService;

    public ContentBodyHtmlProcessor(ImageService imageService, I18nMessageService i18nMessageService) {
        this.imageService = imageService;
        this.i18nMessageService = i18nMessageService;
    }

    /** Validates without changing the accepted client string. */
    public void validate(String html) {
        Preconditions.checkArgument(StringUtils.isNotBlank(html),
                i18nMessageService.get("system.content.body.required"));
        Document document = parse(html);
        validateChildren(document.body());
        boolean hasVisibleText = StringUtils.isNotBlank(
                document.body().text().replace('\u00A0', ' '));
        boolean hasImage = !document.select("img").isEmpty();
        Preconditions.checkArgument(hasVisibleText || hasImage,
                i18nMessageService.get("system.content.body.required"));
    }

    /** Adds public image URLs to a response copy; stored HTML remains untouched. */
    public String present(String html) {
        Document document = parse(html);
        document.outputSettings().prettyPrint(false);
        for (Element image : document.select("img[data-object-key]")) {
            image.attr("src", imageService.getUrl(image.attr("data-object-key")));
        }
        return document.body().html();
    }

    private Document parse(String html) {
        Parser parser = Parser.htmlParser().setTrackErrors(20);
        Document document = Document.createShell("");
        document.body().appendChildren(parser.parseFragmentInput(html, document.body(), ""));
        Preconditions.checkArgument(parser.getErrors().isEmpty(),
                i18nMessageService.get("system.content.body.invalid"));
        return document;
    }

    private void validateChildren(Node parent) {
        for (Node node : parent.childNodes()) {
            Preconditions.checkArgument(node instanceof Element || node instanceof TextNode,
                    i18nMessageService.get("system.content.body.invalid"));
            Preconditions.checkArgument(!(node instanceof Comment) && !(node instanceof DataNode),
                    i18nMessageService.get("system.content.body.invalid"));
            if (node instanceof Element element) {
                validateElement(element);
                validateChildren(element);
            }
        }
    }

    private void validateElement(Element element) {
        String tag = element.normalName();
        Preconditions.checkArgument(ALLOWED_TAGS.contains(tag),
                i18nMessageService.get("system.content.body.invalid"));
        for (Attribute attribute : element.attributes()) {
            validateAttribute(tag, attribute.getKey(), attribute.getValue());
        }
        if ("img".equals(tag)) {
            String objectKey = element.attr("data-object-key");
            String source = element.attr("src");
            boolean managed = StringUtils.isNotBlank(objectKey);
            boolean external = StringUtils.isNotBlank(source);
            Preconditions.checkArgument(managed != external,
                    i18nMessageService.get("system.content.image.invalid"));
            if (managed) {
                Preconditions.checkArgument(imageService.isReady(objectKey),
                        i18nMessageService.get("system.content.image.invalid"));
            } else {
                Preconditions.checkArgument(isSafeExternalImage(source),
                        i18nMessageService.get("system.content.image.invalid"));
            }
        }
    }

    private void validateAttribute(String tag, String name, String value) {
        boolean valid = switch (tag) {
            case "a" -> switch (name) {
                case "href" -> isSafeLink(value);
                case "target" -> "_blank".equals(value);
                case "rel" -> List.of(value.split("\\s+")).stream()
                        .allMatch(Set.of("noopener", "noreferrer", "nofollow")::contains);
                default -> false;
            };
            case "img" -> switch (name) {
                case "data-object-key" -> StringUtils.isNotBlank(value);
                case "src" -> isSafeExternalImage(value);
                case "alt", "title" -> true;
                case "class" -> "vben-tiptap__image".equals(value);
                case "width", "height" -> IMAGE_DIMENSION_VALUE.matcher(value).matches();
                default -> false;
            };
            case "ol" -> "start".equals(name) && value.matches("[1-9][0-9]*");
            case "span" -> "style".equals(name) && isAllowedStyle(tag, value);
            case "mark" -> ("style".equals(name) && isAllowedStyle(tag, value))
                    || ("data-color".equals(name) && isColor(value));
            case "code", "pre" -> "class".equals(name)
                    && CODE_LANGUAGE_CLASS.matcher(value).matches();
            default -> TEXT_ALIGN_TAGS.contains(tag)
                    && "style".equals(name)
                    && isAllowedStyle(tag, value);
        };
        Preconditions.checkArgument(valid, i18nMessageService.get("system.content.body.invalid"));
    }

    private boolean isAllowedStyle(String tag, String style) {
        String[] declarations = style.split(";");
        boolean found = false;
        for (String declaration : declarations) {
            if (declaration.isBlank()) {
                continue;
            }
            String[] parts = declaration.split(":", 2);
            if (parts.length != 2) {
                return false;
            }
            String property = parts[0].trim().toLowerCase(Locale.ROOT);
            String value = parts[1].trim().toLowerCase(Locale.ROOT);
            boolean valid = TEXT_ALIGN_TAGS.contains(tag)
                    ? "text-align".equals(property) && TEXT_ALIGN_VALUE.matcher(value).matches()
                    : "span".equals(tag)
                    ? ("color".equals(property) && isColor(value))
                    || ("font-size".equals(property)
                        && FONT_SIZE_VALUE.matcher(value).matches())
                    : "mark".equals(tag)
                    && "background-color".equals(property) && isColor(value);
            if (!valid) {
                return false;
            }
            found = true;
        }
        return found;
    }

    private boolean isColor(String value) {
        return COLOR_VALUE.matcher(value.trim()).matches();
    }

    private boolean isSafeLink(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return scheme != null
                    && Set.of("http", "https", "mailto", "tel")
                    .contains(scheme.toLowerCase(Locale.ROOT));
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private boolean isSafeExternalImage(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return scheme != null
                    && uri.getHost() != null
                    && Set.of("http", "https").contains(scheme.toLowerCase(Locale.ROOT));
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}
