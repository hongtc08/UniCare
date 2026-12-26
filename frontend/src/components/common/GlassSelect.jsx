import {
  Children,
  Fragment,
  isValidElement,
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { createPortal } from "react-dom";
import { Check, ChevronDown } from "lucide-react";

function extractNodeText(node) {
  if (node == null || typeof node === "boolean") {
    return "";
  }
  if (typeof node === "string" || typeof node === "number") {
    return String(node);
  }
  if (Array.isArray(node)) {
    return node.map(extractNodeText).join("");
  }
  if (isValidElement(node)) {
    return extractNodeText(node.props.children);
  }
  return "";
}

function parseChildElements(children, sections, flatOptions) {
  for (const child of Children.toArray(children)) {
    if (!isValidElement(child)) {
      continue;
    }
    if (child.type === Fragment) {
      parseChildElements(child.props.children, sections, flatOptions);
      continue;
    }
    if (child.type === "optgroup") {
      const groupItems = [];
      for (const optChild of Children.toArray(child.props.children)) {
        if (!isValidElement(optChild) || optChild.type !== "option") {
          continue;
        }
        const label = extractNodeText(optChild.props.children);
        const item = {
          value: String(optChild.props.value ?? label),
          label,
          disabled: Boolean(child.props.disabled || optChild.props.disabled),
          index: flatOptions.length,
        };
        groupItems.push(item);
        flatOptions.push(item);
      }
      if (groupItems.length > 0) {
        sections.push({
          type: "group",
          label: child.props.label ?? "",
          items: groupItems,
        });
      }
      continue;
    }
    if (child.type === "option") {
      const label = extractNodeText(child.props.children);
      const item = {
        value: String(child.props.value ?? label),
        label,
        disabled: Boolean(child.props.disabled),
        index: flatOptions.length,
      };
      sections.push({ type: "option", item });
      flatOptions.push(item);
    }
  }
}

function findNextEnabledIndex(flatOptions, startIndex, step) {
  const len = flatOptions.length;
  if (len === 0) return -1;
  let idx = startIndex;
  for (let count = 0; count < len; count += 1) {
    idx = (idx + step + len) % len;
    if (!flatOptions[idx].disabled) {
      return idx;
    }
  }
  return -1;
}

function findEdgeEnabledIndex(flatOptions, fromEnd = false) {
  if (fromEnd) {
    for (let i = flatOptions.length - 1; i >= 0; i -= 1) {
      if (!flatOptions[i].disabled) return i;
    }
  } else {
    for (let i = 0; i < flatOptions.length; i += 1) {
      if (!flatOptions[i].disabled) return i;
    }
  }
  return -1;
}

function positionPopover(triggerEl, popoverEl) {
  if (!triggerEl || !popoverEl) return;
  const rect = triggerEl.getBoundingClientRect();
  const vw = window.innerWidth;
  const vh = window.innerHeight;
  const gap = 6;
  const margin = 8;

  const minWidth = Math.min(Math.max(rect.width, 180), vw - margin * 2);
  const maxWidth = Math.min(420, vw - margin * 2);

  popoverEl.style.minWidth = `${minWidth}px`;
  popoverEl.style.maxWidth = `${maxWidth}px`;

  const spaceBelow = vh - rect.bottom - gap - margin;
  const spaceAbove = rect.top - gap - margin;
  const openUpward = spaceBelow < 220 && spaceAbove > spaceBelow;
  const availableHeight = Math.max(120, Math.min(300, openUpward ? spaceAbove : spaceBelow));

  popoverEl.style.maxHeight = `${availableHeight}px`;

  const measuredWidth = Math.min(Math.max(popoverEl.offsetWidth, minWidth), maxWidth);
  const clampedLeft = Math.max(margin, Math.min(rect.left, vw - measuredWidth - margin));

  popoverEl.style.left = `${clampedLeft}px`;
  if (openUpward) {
    popoverEl.style.top = "auto";
    popoverEl.style.bottom = `${vh - rect.top + gap}px`;
  } else {
    popoverEl.style.bottom = "auto";
    popoverEl.style.top = `${rect.bottom + gap}px`;
  }
}

export default function GlassSelect({
  id,
  name,
  value,
  onChange,
  disabled = false,
  required = false,
  placeholder,
  children,
  options,
  icon: LeadingIcon = null,
  className = "",
  "aria-label": ariaLabel,
  "aria-invalid": ariaInvalid,
  "aria-describedby": ariaDescribedBy,
}) {
  const generatedId = useId();
  const listboxId = `${generatedId}-listbox`;
  const rootRef = useRef(null);
  const triggerRef = useRef(null);
  const popoverRef = useRef(null);
  const optionRefs = useRef([]);

  const [open, setOpen] = useState(false);
  const [highlightedIndex, setHighlightedIndex] = useState(-1);

  const { sections, flatOptions } = useMemo(() => {
    const parsedSections = [];
    const parsedFlat = [];
    if (Array.isArray(options)) {
      for (const opt of options) {
        const item = {
          value: String(opt?.value ?? ""),
          label: opt?.label != null ? String(opt.label) : String(opt?.value ?? ""),
          disabled: Boolean(opt?.disabled),
          index: parsedFlat.length,
        };
        parsedSections.push({ type: "option", item });
        parsedFlat.push(item);
      }
    } else {
      parseChildElements(children, parsedSections, parsedFlat);
    }
    return { sections: parsedSections, flatOptions: parsedFlat };
  }, [options, children]);

  const currentValue = value == null ? "" : String(value);
  const selectedIndex = flatOptions.findIndex((item) => item.value === currentValue);
  const selectedOption = selectedIndex >= 0 ? flatOptions[selectedIndex] : null;
  const fallbackLabel = placeholder ?? flatOptions[0]?.label ?? "";
  const displayLabel = selectedOption ? selectedOption.label : fallbackLabel;
  const isPlaceholderShown = !selectedOption && Boolean(placeholder);

  const closeMenu = useCallback((restoreFocus = false) => {
    setOpen(false);
    setHighlightedIndex(-1);
    if (restoreFocus) {
      triggerRef.current?.focus();
    }
  }, []);

  const openMenu = useCallback(() => {
    if (disabled || flatOptions.length === 0) return;
    const initialIndex =
      selectedIndex >= 0 && !flatOptions[selectedIndex]?.disabled
        ? selectedIndex
        : findEdgeEnabledIndex(flatOptions, false);
    setHighlightedIndex(initialIndex);
    setOpen(true);
  }, [disabled, flatOptions, selectedIndex]);

  const selectOption = useCallback(
    (item) => {
      if (!item || item.disabled) return;
      onChange?.({ target: { value: item.value, name } });
      closeMenu(true);
    },
    [closeMenu, name, onChange],
  );

  useLayoutEffect(() => {
    if (!open || disabled) return undefined;
    const popoverEl = popoverRef.current;
    const triggerEl = triggerRef.current;
    if (!popoverEl || !triggerEl) return undefined;

    if (typeof popoverEl.showPopover === "function") {
      try {
        if (!popoverEl.matches(":popover-open")) {
          popoverEl.showPopover();
        }
      } catch {
        // Fallback to fixed z-index positioning if top-layer popover API is unavailable.
      }
    }

    const update = () => positionPopover(triggerEl, popoverEl);
    update();
    window.addEventListener("resize", update);
    window.addEventListener("scroll", update, true);

    return () => {
      window.removeEventListener("resize", update);
      window.removeEventListener("scroll", update, true);
      if (typeof popoverEl.hidePopover === "function") {
        try {
          if (popoverEl.matches(":popover-open")) {
            popoverEl.hidePopover();
          }
        } catch {
          // Ignore teardown errors when node is detaching.
        }
      }
    };
  }, [open, disabled]);

  useEffect(() => {
    if (!open) return undefined;
    const handlePointerDown = (event) => {
      if (
        rootRef.current?.contains(event.target) ||
        popoverRef.current?.contains(event.target)
      ) {
        return;
      }
      closeMenu(false);
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        event.stopPropagation();
        closeMenu(true);
      }
    };
    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [open, closeMenu]);

  useEffect(() => {
    if (!open || highlightedIndex < 0) return;
    optionRefs.current[highlightedIndex]?.scrollIntoView({ block: "nearest" });
  }, [open, highlightedIndex]);

  const handleTriggerKeyDown = (event) => {
    if (disabled) return;
    if (!open) {
      if (
        event.key === "ArrowDown" ||
        event.key === "ArrowUp" ||
        event.key === "Enter" ||
        event.key === " "
      ) {
        event.preventDefault();
        openMenu();
      }
      return;
    }

    if (event.key === "ArrowDown") {
      event.preventDefault();
      setHighlightedIndex((prev) => findNextEnabledIndex(flatOptions, prev, 1));
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      setHighlightedIndex((prev) => findNextEnabledIndex(flatOptions, prev, -1));
    } else if (event.key === "Home") {
      event.preventDefault();
      setHighlightedIndex(findEdgeEnabledIndex(flatOptions, false));
    } else if (event.key === "End") {
      event.preventDefault();
      setHighlightedIndex(findEdgeEnabledIndex(flatOptions, true));
    } else if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      if (highlightedIndex >= 0) {
        selectOption(flatOptions[highlightedIndex]);
      } else {
        closeMenu(true);
      }
    } else if (event.key === "Tab") {
      closeMenu(false);
    }
  };

  const renderOption = (item) => {
    const isSelected = item.value === currentValue;
    const isHighlighted = item.index === highlightedIndex;
    return (
      <button
        key={`${item.index}-${item.value}`}
        ref={(el) => {
          optionRefs.current[item.index] = el;
        }}
        id={`${listboxId}-opt-${item.index}`}
        type="button"
        role="option"
        aria-selected={isSelected}
        disabled={item.disabled}
        className={`glass-select-option${isSelected ? " is-selected" : ""}${isHighlighted ? " is-highlighted" : ""}`}
        onMouseEnter={() => {
          if (!item.disabled) setHighlightedIndex(item.index);
        }}
        onClick={() => selectOption(item)}
      >
        <span className="glass-select-option-label">{item.label}</span>
        {isSelected && <Check size={14} className="glass-select-option-check" aria-hidden="true" />}
      </button>
    );
  };

  const activeDescendantId =
    open && highlightedIndex >= 0 ? `${listboxId}-opt-${highlightedIndex}` : undefined;

  return (
    <div ref={rootRef} className="glass-select-root">
      <button
        ref={triggerRef}
        type="button"
        id={id}
        disabled={disabled}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? listboxId : undefined}
        aria-activedescendant={activeDescendantId}
        aria-label={ariaLabel}
        aria-invalid={ariaInvalid}
        aria-describedby={ariaDescribedBy}
        className={`glass-select-trigger${open ? " is-open" : ""}${className ? ` ${className}` : ""}`}
        onClick={() => {
          if (open) closeMenu(false);
          else openMenu();
        }}
        onKeyDown={handleTriggerKeyDown}
      >
        {LeadingIcon && (
          <LeadingIcon size={15} className="glass-control-leading-icon" aria-hidden="true" />
        )}
        <span className={`glass-select-value${isPlaceholderShown ? " is-placeholder" : ""}`}>
          {displayLabel}
        </span>
        <ChevronDown
          size={15}
          className={`glass-select-chevron${open ? " is-open" : ""}`}
          aria-hidden="true"
        />
      </button>

      {required && (
        <input
          className="sr-only"
          tabIndex={-1}
          aria-hidden="true"
          required
          value={currentValue}
          onChange={() => {}}
        />
      )}

      {open &&
        !disabled &&
        createPortal(
          <div
            ref={popoverRef}
            id={listboxId}
            role="listbox"
            tabIndex={-1}
            popover="manual"
            aria-label={ariaLabel}
            className="glass-select-popover"
            onKeyDown={handleTriggerKeyDown}
          >
            {sections.map((section, sectionIdx) => {
              if (section.type === "group") {
                return (
                  <div
                    key={`group-${sectionIdx}-${section.label}`}
                    role="group"
                    aria-label={section.label}
                    className="glass-select-group"
                  >
                    <div className="glass-select-group-label" aria-hidden="true">
                      {section.label}
                    </div>
                    {section.items.map(renderOption)}
                  </div>
                );
              }
              return renderOption(section.item);
            })}
          </div>,
          document.body,
        )}
    </div>
  );
}
