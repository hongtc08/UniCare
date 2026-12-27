/**
 * Helper nén ảnh phía client bằng Canvas (maxWidth: 800px, quality: 0.7)
 * và chuyển đổi giữa Blocks <-> Markdown cho trình soạn Cẩm nang (UC-12).
 *
 * Khi BE2 hoàn thiện API `POST /api/admin/handbooks/images`, chỉ cần thay phần
 * trả về Data URL trong `uploadOrCompressHandbookImage` bằng lời gọi axiosClient.post.
 */
export async function uploadOrCompressHandbookImage(
  file,
  { maxWidth = 800, quality = 0.7 } = {}
) {
  if (!file || !file.type?.startsWith("image/")) {
    throw new Error("Vui lòng chọn tệp hình ảnh hợp lệ (JPG, PNG, WEBP).");
  }

  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Không thể đọc tệp hình ảnh."));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("Tệp hình ảnh bị lỗi hoặc không được hỗ trợ."));
      img.onload = () => {
        const scale = img.width > maxWidth ? maxWidth / img.width : 1;
        const targetWidth = Math.round(img.width * scale);
        const targetHeight = Math.round(img.height * scale);

        const canvas = document.createElement("canvas");
        canvas.width = targetWidth;
        canvas.height = targetHeight;
        const ctx = canvas.getContext("2d");
        if (!ctx) {
          reject(new Error("Trình duyệt không hỗ trợ nén ảnh Canvas."));
          return;
        }
        ctx.drawImage(img, 0, 0, targetWidth, targetHeight);
        const dataUrl = canvas.toDataURL("image/jpeg", quality);
        resolve(dataUrl);
      };
      img.src = String(reader.result || "");
    };
    reader.readAsDataURL(file);
  });
}

let blockSeq = 1;
export function createBlock(type = "text", initial = {}) {
  blockSeq += 1;
  return {
    id: `blk-${Date.now()}-${blockSeq}`,
    type,
    text: initial.text || "",
    url: initial.url || "",
    caption: initial.caption || "",
  };
}

/**
 * Chuyển chuỗi Markdown (có thể chứa `![caption](url)`) thành danh sách blocks để soạn thảo.
 */
export function parseMarkdownToBlocks(content) {
  if (!content || !String(content).trim()) {
    return [createBlock("text", { text: "" })];
  }
  const blocks = [];
  const regex = /!\[([^\]]*)\]\(([^)]+)\)/g;
  let lastIndex = 0;
  let match;

  while ((match = regex.exec(content)) !== null) {
    const before = content.slice(lastIndex, match.index).trim();
    if (before) {
      blocks.push(createBlock("text", { text: before }));
    }
    blocks.push(
      createBlock("image", {
        caption: match[1] || "",
        url: match[2] || "",
      })
    );
    lastIndex = regex.lastIndex;
  }

  const after = content.slice(lastIndex).trim();
  if (after) {
    blocks.push(createBlock("text", { text: after }));
  }

  return blocks.length > 0 ? blocks : [createBlock("text", { text: "" })];
}

/**
 * Chuyển danh sách blocks thành chuỗi Markdown chuẩn để lưu vào HandbookRequest.content.
 */
export function serializeBlocksToMarkdown(blocks) {
  if (!Array.isArray(blocks)) return "";
  return blocks
    .map((b) => {
      if (b.type === "image") {
        const url = String(b.url || "").trim();
        if (!url) return "";
        const cap = String(b.caption || "Ảnh minh họa").replace(/[[\]]/g, "").trim();
        return `![${cap}](${url})`;
      }
      return String(b.text || "").trim();
    })
    .filter(Boolean)
    .join("\n\n");
}

/**
 * Trích xuất đoạn tóm tắt thuần văn bản (bỏ cú pháp ảnh Markdown) cho danh sách bài viết.
 */
export function extractPlainExcerpt(content) {
  if (!content) return "";
  return String(content)
    .replace(/!\[[^\]]*\]\([^)]+\)/g, " ")
    .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
    .replace(/(^|\n)\s{0,3}#{1,6}\s+/g, " ")
    .replace(/(^|\n)\s*[-*•]\s+/g, " ")
    .replace(/[*_`~#>]+/g, "")
    .replace(/\s+/g, " ")
    .trim();
}

/**
 * Lấy ảnh đại diện (thumbnail) thống nhất cho bài viết Cẩm nang:
 * Ưu tiên ảnh minh họa đầu tiên trong nội dung Markdown,
 * fallback về `coverImageUrl` cho các bài viết cũ.
 */
export function getHandbookThumbnail(article) {
  if (!article) return null;
  const content = String(article.content || "");
  const match = content.match(/!\[([^\]]*)\]\(([^)]+)\)/);
  if (match && match[2]?.trim()) {
    return {
      url: match[2].trim(),
      caption: (match[1] || "").trim(),
    };
  }
  const fallback = String(article.coverImageUrl || "").trim();
  if (fallback) {
    return {
      url: fallback,
      caption: "",
    };
  }
  return null;
}
