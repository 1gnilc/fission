export function hasRichTextContent(body: string) {
  const template = document.createElement('template');
  template.innerHTML = body;
  return Boolean(
    template.content.textContent?.trim() ||
    template.content.querySelector('img'),
  );
}
