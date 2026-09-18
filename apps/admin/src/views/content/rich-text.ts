/** 按可见文本或图片判断正文是否为空；这只是表单必填判断，不承担 HTML 安全清洗。 */
export function hasRichTextContent(body: string) {
  const template = document.createElement('template');
  template.innerHTML = body;
  return Boolean(
    template.content.textContent?.trim() ||
    template.content.querySelector('img'),
  );
}
