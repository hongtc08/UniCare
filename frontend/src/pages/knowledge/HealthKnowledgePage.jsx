import { useCallback, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import {
  ArrowRight,
  BookOpen,
  Clock3,
  Heart,
  Leaf,
  Moon,
  Search,
  Wind,
  X,
} from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import {
  extractPlainExcerpt,
  parseMarkdownToBlocks,
} from "../../utils/handbookImageHelper";

const topics = {
  STRESS_MANAGEMENT: {
    label: "Quản lý căng thẳng",
    Icon: Wind,
    coverClass: "bg-gradient-to-br from-blue-50 to-indigo-100/80 text-blue-600",
    badgeClass: "bg-blue-50 text-blue-700 border-blue-200",
  },
  RELAXATION: {
    label: "Thư giãn",
    Icon: Leaf,
    coverClass: "bg-gradient-to-br from-emerald-50 to-teal-100/80 text-emerald-600",
    badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  SLEEP_HYGIENE: {
    label: "Cải thiện giấc ngủ",
    Icon: Moon,
    coverClass: "bg-gradient-to-br from-indigo-50 to-purple-100/80 text-indigo-600",
    badgeClass: "bg-indigo-50 text-indigo-700 border-indigo-200",
  },
  ANXIETY_COPING: {
    label: "Đối phó lo âu",
    Icon: Wind,
    coverClass: "bg-gradient-to-br from-sky-50 to-cyan-100/80 text-sky-600",
    badgeClass: "bg-sky-50 text-sky-700 border-sky-200",
  },
  EMOTION_BALANCE: {
    label: "Cân bằng cảm xúc",
    Icon: Heart,
    coverClass: "bg-gradient-to-br from-rose-50 to-pink-100/80 text-rose-600",
    badgeClass: "bg-rose-50 text-rose-700 border-rose-200",
  },
};

const dateFormat = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  timeZone: "Asia/Ho_Chi_Minh",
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
    const headingMatch = line.match(/^#{1,4}\s+(.+)$/);
    if (headingMatch) {
      flushList(idx);
      elements.push(
        <h3
          key={`h-${idx}`}
          className="text-base font-bold text-slate-900 mt-4 mb-2 first:mt-0"
        >
          {renderInlineBold(headingMatch[1])}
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

  return (
    <div className="flex items-center gap-2.5 text-xs text-slate-500 tabular-nums">
      {article.publishedAt && Number.isFinite(date.getTime()) && (
        <time dateTime={article.publishedAt}>{dateFormat.format(date)}</time>
      )}
      {minutes > 0 && (
        <span className="inline-flex items-center gap-1">
          <Clock3 className="w-3.5 h-3.5 text-slate-400" aria-hidden="true" />
          <span>{minutes} phút đọc</span>
        </span>
      )}
    </div>
  );
}

function TopicBadge({ topic }) {
  const cfg = topics[topic];
  if (!cfg) return null;
  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${cfg.badgeClass}`}
    >
      {cfg.label}
    </span>
  );
}

function ArticleCard({ article, onOpen }) {
  const cfg = topics[article.topic];
  const Icon = cfg?.Icon ?? BookOpen;
  const blocks = parseMarkdownToBlocks(article.content || "");
  const firstImage = blocks.find((b) => b.type === "image" && b.url)?.url;
  const coverUrl = article.coverImageUrl || firstImage;
  const cleanExcerpt = extractPlainExcerpt(article.summary || article.content || "");

  return (
    <article className="bg-white rounded-2xl border border-slate-200/90 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 overflow-hidden flex flex-col h-full">
      <div
        className={`h-44 relative flex items-center justify-center overflow-hidden ${
          cfg?.coverClass || "bg-slate-100 text-slate-500"
        }`}
        aria-hidden="true"
      >
        <Icon size={44} strokeWidth={1.5} />
        {coverUrl && (
          <img
            src={coverUrl}
            alt=""
            loading="lazy"
            referrerPolicy="no-referrer"
            className="absolute inset-0 w-full h-full object-cover"
            onError={(event) => {
              event.currentTarget.hidden = true;
            }}
          />
        )}
      </div>

      <div className="p-5 flex-1 flex flex-col gap-3">
        <div>
          <TopicBadge topic={article.topic} />
        </div>

        <h2 className="text-base font-bold text-slate-900 leading-snug line-clamp-2 m-0">
          {article.title}
        </h2>

        {cleanExcerpt && (
          <p className="text-sm text-slate-600 line-clamp-3 leading-relaxed m-0">
            {cleanExcerpt}
          </p>
        )}

        <footer className="mt-auto pt-3.5 border-t border-slate-100 flex items-center justify-between gap-2">
          <ArticleMetadata article={article} />
          <button
            type="button"
            onClick={onOpen}
            aria-label={`Đọc bài: ${article.title}`}
            className="inline-flex items-center gap-1 text-xs font-semibold text-blue-600 hover:text-blue-700 whitespace-nowrap shrink-0 transition-colors"
          >
            <span>Đọc bài</span>
            <ArrowRight className="w-4 h-4" aria-hidden="true" />
          </button>
        </footer>
      </div>
    </article>
  );
}

function QueryError({ error, reload }) {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card p-10 text-center space-y-3">
      <p role="alert" className="text-sm font-semibold text-rose-700">
        {error}
      </p>
      <button
        type="button"
        onClick={reload}
        className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
      >
        Thử lại
      </button>
    </div>
  );
}

function HandbookArticle({ id, onClose }) {
  const request = useCallback((signal) => handbookApi.detail(id, signal), [id]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const blocks = !loading && !error && data ? parseMarkdownToBlocks(data.content || "") : [];

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="handbook-reader-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-2xl w-full max-h-[90vh] flex flex-col overflow-hidden">
        {/* Header Modal */}
        <div className="px-6 py-4 bg-emerald-50/70 border-b border-emerald-100 flex items-start justify-between gap-3 shrink-0">
          <div className="flex items-start gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-white border border-emerald-200/80 text-emerald-600 shadow-xs flex items-center justify-center shrink-0 mt-0.5">
              <BookOpen className="w-5 h-5" aria-hidden="true" />
            </div>
            <div className="space-y-1.5 min-w-0">
              {!loading && !error && data?.topic && <TopicBadge topic={data.topic} />}
              <h2
                id="handbook-reader-title"
                className="text-lg font-bold text-slate-900 leading-snug m-0"
              >
                {loading || error ? "Đọc bài viết" : data.title}
              </h2>
              {!loading && !error && data && <ArticleMetadata article={data} />}
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-emerald-100/70 rounded-lg flex items-center justify-center transition-colors shrink-0"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body Modal */}
        <div className="max-h-[65vh] overflow-y-auto p-6 text-sm leading-relaxed text-slate-700 flex-1">
          {loading ? (
            <div className="space-y-3 animate-pulse" role="status">
              <div className="h-4 bg-slate-100 rounded w-3/4" />
              <div className="h-4 bg-slate-100 rounded w-full" />
              <div className="h-4 bg-slate-100 rounded w-5/6" />
            </div>
          ) : error ? (
            <QueryError error={error} reload={reload} />
          ) : (
            <div className="space-y-3">
              {blocks.map((block) =>
                block.type === "image" && block.url ? (
                  <figure key={block.id} className="my-3 space-y-1.5">
                    <img
                      src={block.url}
                      alt={block.caption || "Ảnh minh họa"}
                      className="w-full max-h-96 rounded-xl border border-slate-200 object-cover"
                    />
                    {block.caption && (
                      <figcaption className="text-xs text-slate-500 text-center italic">
                        {block.caption}
                      </figcaption>
                    )}
                  </figure>
                ) : (
                  <MarkdownTextBlock key={block.id} text={block.text} />
                )
              )}
            </div>
          )}
        </div>

        {/* Footer Modal */}
        <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end shrink-0">
          <button
            type="button"
            onClick={onClose}
            className="h-10 px-5 rounded-xl border border-slate-300 bg-white text-sm font-medium text-slate-700 hover:bg-slate-50 transition-colors"
          >
            Đóng
          </button>
        </div>
      </div>
    </div>,
    document.body
  );
}

export default function HealthKnowledgePage() {
  const [draft, setDraft] = useState("");
  const [keyword, setKeyword] = useState("");
  const [topic, setTopic] = useState("");
  const [articleId, setArticleId] = useState(null);
  const search = useRef(null);
  const query = draft.trim();

  useEffect(() => {
    const timeout = window.setTimeout(() => setKeyword(query), 280);
    return () => window.clearTimeout(timeout);
  }, [query]);

  const request = useCallback(
    (signal) => handbookApi.list({ keyword, topic }, signal),
    [keyword, topic]
  );
  const { data, loading, error, reload } = useAppointmentQuery(request);

  function clearSearch() {
    setDraft("");
    setKeyword("");
    search.current?.focus();
  }

  return (
    <section
      className="w-full max-w-[1440px] mx-auto space-y-5"
      aria-labelledby="handbook-title"
    >
      <header>
        <h1
          id="handbook-title"
          className="text-2xl font-bold text-slate-900 tracking-tight m-0"
        >
          Cẩm nang sức khỏe tinh thần
        </h1>
        <p className="text-xs sm:text-sm text-slate-500 mt-0.5 mb-0">
          Tìm bài viết về cảm xúc, giấc ngủ và cách chăm sóc sức khỏe tinh thần.
        </p>
      </header>

      {/* Thanh tìm kiếm & lọc chủ đề */}
      <div className="bg-white rounded-2xl shadow-card p-4 border border-slate-200/80 space-y-3.5">
        <form
          role="search"
          aria-label="Tìm trong cẩm nang"
          onSubmit={(event) => {
            event.preventDefault();
            setKeyword(query);
          }}
        >
          <div className="relative max-w-md">
            <Search
              className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none"
              aria-hidden="true"
            />
            <input
              ref={search}
              id="handbook-keyword"
              type="search"
              value={draft}
              onChange={(event) => {
                setDraft(event.target.value);
                if (!event.target.value.trim()) setKeyword("");
              }}
              placeholder="Tìm theo từ khóa (VD: giấc ngủ, thư giãn...)"
              className="w-full h-10 pl-10 pr-9 text-sm bg-slate-50 focus:bg-white border border-slate-200 rounded-xl text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
            />
            {draft && (
              <button
                type="button"
                aria-label="Xóa từ khóa"
                onClick={clearSearch}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
              >
                <X className="w-4 h-4" aria-hidden="true" />
              </button>
            )}
          </div>
        </form>

        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Chủ đề bài viết">
          <button
            type="button"
            aria-pressed={!topic}
            onClick={() => setTopic("")}
            className={`h-9 px-3.5 rounded-xl text-xs font-semibold transition-all ${
              !topic
                ? "bg-blue-600 text-white shadow-sm"
                : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
            }`}
          >
            Tất cả
          </button>
          {Object.entries(topics).map(([value, { label }]) => (
            <button
              type="button"
              key={value}
              aria-pressed={topic === value}
              onClick={() => setTopic(value)}
              className={`h-9 px-3.5 rounded-xl text-xs font-semibold transition-all ${
                topic === value
                  ? "bg-blue-600 text-white shadow-sm"
                  : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {loading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5 animate-pulse" role="status">
          {[1, 2, 3].map((i) => (
            <div key={i} className="h-80 rounded-2xl bg-white border border-slate-200/80" />
          ))}
        </div>
      ) : error ? (
        <QueryError error={error} reload={reload} />
      ) : data.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card p-14 text-center space-y-3 text-slate-500">
          <BookOpen className="w-9 h-9 mx-auto text-slate-300" aria-hidden="true" />
          <p className="text-sm font-semibold text-slate-700">
            {keyword || topic
              ? "Không tìm thấy bài viết phù hợp."
              : "Chưa có bài viết được công bố."}
          </p>
          {(keyword || topic) && (
            <button
              type="button"
              onClick={() => {
                clearSearch();
                setTopic("");
              }}
              className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
            >
              Xóa bộ lọc
            </button>
          )}
        </div>
      ) : (
        <ul className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5 list-none p-0 m-0">
          {data.map((article) => (
            <li key={article.id}>
              <ArticleCard
                article={article}
                onOpen={() => setArticleId(article.id)}
              />
            </li>
          ))}
        </ul>
      )}

      {articleId != null && (
        <HandbookArticle id={articleId} onClose={() => setArticleId(null)} />
      )}
    </section>
  );
}
