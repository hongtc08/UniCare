import { useCallback, useEffect, useId, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { BookOpen, Check, CheckCircle2, Clock3, Heart, Leaf, Moon, PenSquare, Search, Wind, X } from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import { notificationApi } from "../../api/notificationApi";
import { useAuth } from "../../hooks/useAuth";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import {
  extractPlainExcerpt,
  getHandbookThumbnail,
  parseMarkdownToBlocks,
} from "../../utils/handbookImageHelper";
import AdminHandbookApprovalPanel from "../../components/admin/AdminHandbookApprovalPanel";
import DoctorHandbookPanel from "../../components/doctor/DoctorHandbookPanel";
import "./HealthKnowledgePage.css";

const topics = {
  STRESS_MANAGEMENT: { label: "Quản lý căng thẳng", Icon: Wind, tone: "blue" },
  RELAXATION: { label: "Thư giãn", Icon: Leaf, tone: "green" },
  SLEEP_HYGIENE: { label: "Cải thiện giấc ngủ", Icon: Moon, tone: "blue" },
  ANXIETY_COPING: { label: "Đối phó lo âu", Icon: Wind, tone: "teal" },
  EMOTION_BALANCE: { label: "Cân bằng cảm xúc", Icon: Heart, tone: "rose" },
};
const dateFormat = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric", timeZone: "Asia/Ho_Chi_Minh",
});

function renderInlineBold(text) {
  const parts = String(text || "").split(/(\*\*[^*]+\*\*)/g);
  return parts.map((part, idx) =>
    part.startsWith("**") && part.endsWith("**") ? (
      <strong key={idx} className="font-semibold text-slate-900">
        {part.slice(2, -2)}
      </strong>
    ) : (
      <span key={idx}>{part}</span>
    )
  );
}

function MarkdownTextBlock({ text }) {
  const lines = String(text || "").split(/\r?\n/);
  const elements = [];
  let listItems = [];

  const flushList = (keySuffix) => {
    if (listItems.length > 0) {
      elements.push(
        <ul
          key={`list-${keySuffix}`}
          className="list-disc pl-5 space-y-1.5 my-2 text-slate-700 leading-relaxed"
        >
          {listItems.map((item, idx) => (
            <li key={idx}>{renderInlineBold(item)}</li>
          ))}
        </ul>
      );
      listItems = [];
    }
  };

  lines.forEach((rawLine, idx) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(idx);
      return;
    }
    const headingMatch = line.match(/^(#{1,4})\s+(.+)$/);
    if (headingMatch) {
      flushList(idx);
      const level = headingMatch[1].length;
      const headingClass =
        level === 1
          ? "text-xl font-bold text-slate-900 mt-4 mb-2 first:mt-0"
          : level === 2
          ? "text-lg font-bold text-slate-900 mt-3.5 mb-1.5 first:mt-0"
          : level === 3
          ? "text-base font-bold text-slate-900 mt-3 mb-1.5 first:mt-0"
          : "text-sm font-bold text-slate-900 mt-2.5 mb-1 first:mt-0";
      elements.push(
        <h3 key={`h-${idx}`} className={headingClass}>
          {renderInlineBold(headingMatch[2])}
        </h3>
      );
      return;
    }
    const listMatch = line.match(/^[-*•]\s+(.+)$/);
    if (listMatch) {
      listItems.push(listMatch[1]);
      return;
    }
    flushList(idx);
    elements.push(
      <p key={`p-${idx}`} className="mb-2.5 last:mb-0 leading-relaxed text-slate-700">
        {renderInlineBold(line)}
      </p>
    );
  });

  flushList("end");
  return <>{elements}</>;
}

function ArticleMetadata({ article }) {
  const date = new Date(article.publishedAt);
  const plain = extractPlainExcerpt(article.content || "");
  const minutes = plain ? Math.max(1, Math.ceil(plain.split(/\s+/u).length / 200)) : 0;
  return <div className="handbook-meta">
    {article.publishedAt && Number.isFinite(date.getTime()) && <time dateTime={article.publishedAt}>{dateFormat.format(date)}</time>}
    {minutes > 0 && <span><Clock3 size={14} aria-hidden="true" />{minutes} phút đọc</span>}
  </div>;
}

function TopicBadge({ topic }) {
  const config = topics[topic];
  return config ? <span className={`handbook-topic-badge tone-${config.tone}`}>{config.label}</span> : null;
}

function ArticleImage({ url, caption = "", cover = false }) {
  const [failed, setFailed] = useState(false);
  if (!url || failed) return null;
  const image = <img src={url} alt={cover ? "" : caption || "Ảnh minh họa bài viết"} loading="lazy"
    referrerPolicy="no-referrer" onError={() => setFailed(true)} />;
  return <figure className={cover ? "handbook-card-image" : "handbook-article-image"}>
    {image}
    {!cover && caption && <figcaption>{caption}</figcaption>}
  </figure>;
}

function ArticleCard({ article }) {
  const [expanded, setExpanded] = useState(false);
  const [hasOpened, setHasOpened] = useState(false);
  const post = useRef(null);
  const expandButton = useRef(null);
  const contentId = useId();
  const request = useCallback((signal) => hasOpened ? handbookApi.detail(article.id, signal) : Promise.resolve(null), [hasOpened, article.id]);
  const detail = useAppointmentQuery(request);
  const source = detail.data?.title ? detail.data : article;
  const blocks = parseMarkdownToBlocks(source.content || "");
  const textBlocks = blocks.filter((block) => block.type !== "image" && block.text?.trim());
  const inlineImages = blocks.filter((block) => block.type === "image" && block.url);
  const content = extractPlainExcerpt(source.content || source.summary || "");
  const previewText = String(article.content || article.summary || "").split(/\r?\n/).map(extractPlainExcerpt).join("\n").trim();
  const canExpand =
    !article.content ||
    previewText.length > 280 ||
    previewText.split("\n").length > 4 ||
    inlineImages.length > 1 ||
    blocks.length > 2;
  const thumbnail = getHandbookThumbnail(source);
  const collapsedMarkdown = textBlocks.map((block) => block.text).join("\n\n");

  function toggle() {
    setHasOpened(true);
    setExpanded((value) => !value);
    requestAnimationFrame(() => expandButton.current?.focus({ preventScroll: true }));
    if (expanded && post.current?.getBoundingClientRect().top < 0) {
      requestAnimationFrame(() => post.current?.scrollIntoView({ block: "start" }));
    }
  }

  const toggleButton = <button ref={expandButton} type="button" className="handbook-expand-toggle"
    aria-expanded={expanded} aria-controls={contentId} onClick={toggle}>
    {expanded ? "Thu gọn" : "Xem thêm"}
  </button>;

  const renderOrderedBlocks = () => (
    <div className="handbook-prose space-y-3">
      {blocks.length > 0 ? (
        blocks.map((block, index) =>
          block.type === "image" && block.url ? (
            <ArticleImage key={block.id || `img-${index}`} url={block.url} caption={block.caption} />
          ) : block.text?.trim() ? (
            <MarkdownTextBlock key={block.id || `txt-${index}`} text={block.text} />
          ) : null
        )
      ) : (
        content && <p>{content}</p>
      )}
    </div>
  );

  return <article className="handbook-card" ref={post}>
    <header className="handbook-post-header">
      <span className="handbook-publisher-avatar" aria-hidden="true"><Heart size={21} /></span>
      <div className="handbook-publisher"><strong>UniCare</strong><ArticleMetadata article={article} /></div>
      <TopicBadge topic={article.topic} />
    </header>
    <div className="handbook-card-copy">
      <h3>{article.title}</h3>
      <div id={contentId} className="handbook-post-text">
        {expanded ? (
          detail.loading ? (
            <ArticleSkeleton />
          ) : detail.error ? (
            <QueryError error={detail.error} reload={detail.reload} />
          ) : (
            renderOrderedBlocks()
          )
        ) : canExpand ? (
          <div className="handbook-prose line-clamp-4 overflow-hidden">
            {collapsedMarkdown ? (
              <MarkdownTextBlock text={collapsedMarkdown} />
            ) : (
              content && <p>{content}</p>
            )}
          </div>
        ) : (
          renderOrderedBlocks()
        )}
      </div>
      {canExpand && toggleButton}
    </div>
    {!expanded && canExpand && thumbnail && (
      <div className="handbook-post-media" aria-label="Ảnh đại diện bài viết">
        <ArticleImage url={thumbnail.url} caption={thumbnail.caption} cover />
      </div>
    )}
    {(expanded || !canExpand) && inlineImages.length === 0 && thumbnail && (
      <div className="handbook-post-media" aria-label="Ảnh trong bài viết">
        <ArticleImage url={thumbnail.url} caption={thumbnail.caption} cover />
      </div>
    )}
  </article>;
}

function QueryError({ error, reload }) {
  return <div className="handbook-state">
    <p role="alert">{error}</p>
    <button type="button" className="button secondary" onClick={reload}>Thử lại</button>
  </div>;
}

function ArticleSkeleton() {
  return <div className="handbook-skeleton" role="status" aria-label="Đang tải bài viết">
    <span /><span /><span /><span />
  </div>;
}


export default function HealthKnowledgePage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const isAdmin = user?.role === "BAN_QUAN_LY";
  const isDoctor = user?.role === "NHAN_VIEN_Y_TE";
  const adminTab = isAdmin && searchParams.get("tab") === "approval" ? "approval" : "feed";
  const doctorTab = isDoctor && searchParams.get("tab") === "mine" ? "mine" : "feed";
  const [pendingCount, setPendingCount] = useState(0);
  const [pendingRevision, setPendingRevision] = useState(0);
  const [doctorAttentionCount, setDoctorAttentionCount] = useState(0);
  const [doctorRevision, setDoctorRevision] = useState(0);

  const [draft, setDraft] = useState("");
  const [keyword, setKeyword] = useState("");
  const [topic, setTopic] = useState("");
  const search = useRef(null);
  const query = draft.trim();
  useEffect(() => {
    const timeout = window.setTimeout(() => setKeyword(query), 280);
    return () => window.clearTimeout(timeout);
  }, [query]);
  const request = useCallback((signal) => handbookApi.list({ keyword, topic }, signal), [keyword, topic]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const filtered = Boolean(keyword || topic);

  useEffect(() => {
    if (!isAdmin) return;
    let active = true;
    notificationApi
      .getAdminHandbooks({ status: "PENDING" })
      .then((list) => {
        if (!active) return;
        setPendingCount(Array.isArray(list) ? list.length : 0);
      })
      .catch(() => {
        // Không ảnh hưởng luồng xem cẩm nang nếu API chưa sẵn sàng
      });
    return () => {
      active = false;
    };
  }, [isAdmin, pendingRevision]);

  const handleApprovalChanged = useCallback(() => {
    setPendingRevision((prev) => prev + 1);
    reload();
  }, [reload]);

  useEffect(() => {
    if (!isDoctor) return;
    let active = true;
    const controller = new AbortController();
    handbookApi
      .listMine({}, controller.signal)
      .then((list) => {
        if (!active) return;
        const count = Array.isArray(list)
          ? list.filter((item) => item.status === "PENDING" || item.status === "REJECTED").length
          : 0;
        setDoctorAttentionCount(count);
      })
      .catch(() => {
        // Không ảnh hưởng luồng xem cẩm nang nếu API chưa sẵn sàng
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [isDoctor, doctorRevision]);

  const handleDoctorChanged = useCallback(() => {
    setDoctorRevision((prev) => prev + 1);
    reload();
  }, [reload]);

  function clearSearch() {
    setDraft(""); setKeyword(""); search.current?.focus();
  }
  function clearFilters() {
    clearSearch(); setTopic("");
  }

  return <section className="handbook-page" aria-labelledby="handbook-title">
    <header className="handbook-heading">
      <div><h1 id="handbook-title">Cẩm nang tinh thần</h1><p>Hiểu cảm xúc của mình. Chăm sóc bản thân mỗi ngày.</p></div>
      {(!isAdmin || adminTab === "feed") && (!isDoctor || doctorTab === "feed") && (
        <form className="handbook-search" role="search" aria-label="Tìm trong cẩm nang" onSubmit={(event) => { event.preventDefault(); setKeyword(query); }}>
          <Search size={18} aria-hidden="true" />
          <input ref={search} type="search" aria-label="Tìm bài viết" placeholder="Tìm bài viết, chủ đề…" value={draft}
            onChange={(event) => { setDraft(event.target.value); if (!event.target.value.trim()) setKeyword(""); }} />
          {draft && <button type="button" aria-label="Xóa từ khóa" onClick={clearSearch}><X size={16} /></button>}
        </form>
      )}
    </header>

    {isAdmin && (
      <div className="mb-4">
        <div
          className="inline-flex p-1 rounded-xl bg-white border border-slate-200/80 shadow-xs gap-1"
          role="tablist"
          aria-label="Chế độ xem và duyệt cẩm nang"
        >
          <button
            type="button"
            role="tab"
            aria-selected={adminTab === "feed"}
            onClick={() => setSearchParams({}, { replace: true })}
            className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all ${
              adminTab === "feed"
                ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
                : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
            }`}
          >
            <BookOpen className="w-4 h-4" />
            <span>Xem cẩm nang</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={adminTab === "approval"}
            onClick={() => setSearchParams({ tab: "approval" }, { replace: true })}
            className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all ${
              adminTab === "approval"
                ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
                : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
            }`}
          >
            <CheckCircle2 className="w-4 h-4" />
            <span>Duyệt cẩm nang</span>
            {pendingCount > 0 && (
              <span
                className={`px-2 py-0.5 rounded-full text-xs font-bold tabular-nums ${
                  adminTab === "approval"
                    ? "bg-white/20 text-white"
                    : "bg-amber-100 text-amber-800"
                }`}
              >
                {pendingCount}
              </span>
            )}
          </button>
        </div>
      </div>
    )}

    {isDoctor && (
      <div className="mb-4">
        <div
          className="inline-flex p-1 rounded-xl bg-white/80 backdrop-blur-md border border-slate-200/80 shadow-xs gap-1"
          role="tablist"
          aria-label="Chế độ xem và soạn thảo cẩm nang"
        >
          <button
            type="button"
            role="tab"
            aria-selected={doctorTab === "feed"}
            onClick={() => setSearchParams({}, { replace: true })}
            className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all cursor-pointer ${
              doctorTab === "feed"
                ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
                : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
            }`}
          >
            <BookOpen className="w-4 h-4" />
            <span>Xem cẩm nang</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={doctorTab === "mine"}
            onClick={() => setSearchParams({ tab: "mine" }, { replace: true })}
            className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all cursor-pointer ${
              doctorTab === "mine"
                ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
                : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
            }`}
          >
            <PenSquare className="w-4 h-4" />
            <span>Bài viết của tôi</span>
            {doctorAttentionCount > 0 && (
              <span
                className={`px-2 py-0.5 rounded-full text-xs font-bold tabular-nums ${
                  doctorTab === "mine"
                    ? "bg-white/20 text-white"
                    : "bg-amber-100 text-amber-800"
                }`}
              >
                {doctorAttentionCount}
              </span>
            )}
          </button>
        </div>
      </div>
    )}

    {isAdmin && adminTab === "approval" ? (
      <AdminHandbookApprovalPanel onStatusChanged={handleApprovalChanged} />
    ) : isDoctor && doctorTab === "mine" ? (
      <DoctorHandbookPanel onChanged={handleDoctorChanged} />
    ) : (
    <div className="handbook-layout">
      <aside className="handbook-sidebar">
        <h2>Khám phá chủ đề</h2>
        <nav aria-label="Chủ đề bài viết" className="handbook-topics">
          <button type="button" aria-pressed={!topic} onClick={() => setTopic("")}><BookOpen size={18} aria-hidden="true" /><span>Tất cả bài viết</span>{!topic && <Check size={16} aria-hidden="true" />}</button>
          {Object.entries(topics).map(([value, { label, Icon }]) => <button type="button" key={value} aria-pressed={topic === value} onClick={() => setTopic(value)}>
            <Icon size={18} aria-hidden="true" /><span>{label}</span>{topic === value && <Check size={16} aria-hidden="true" />}
          </button>)}
        </nav>
        <p className="handbook-sidebar-note">Chọn điều bạn quan tâm để tìm những bài viết phù hợp.</p>
      </aside>
      <div className="handbook-results" aria-busy={loading}>
        <header className="handbook-results-heading">
          <div><h2>{topic ? topics[topic].label : keyword ? "Kết quả tìm kiếm" : "Dành thời gian cho chính mình"}</h2>
            {keyword && <p>Kết quả cho “{keyword}”</p>}
          </div>
          {!loading && !error && <span role="status">{data.length} bài viết</span>}
        </header>
        {loading ? <div className="handbook-feed">{[1, 2, 3].map((key) => <ArticleSkeleton key={key} />)}</div>
          : error ? <QueryError error={error} reload={reload} />
          : data.length === 0 ? <div className="handbook-state">
            <BookOpen size={28} aria-hidden="true" />
            <h3>{filtered ? "Chưa tìm thấy bài viết phù hợp" : "Cẩm nang đang được cập nhật"}</h3>
            <p>{filtered ? "Thử một từ khóa khác hoặc khám phá thêm các chủ đề." : "Các bài viết mới sẽ xuất hiện tại đây khi được công bố."}</p>
            {filtered && <button type="button" className="button secondary" onClick={clearFilters}>Xóa bộ lọc</button>}
          </div>
          : <ul className="handbook-feed">{data.map((article) => <li key={article.id}>
            <ArticleCard article={article} />
          </li>)}</ul>}
      </div>
    </div>
    )}
  </section>;
}
