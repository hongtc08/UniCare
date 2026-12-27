export const pressureAspects = [
  { key: "studyPressure", label: "Học tập" },
  { key: "financialPressure", label: "Tài chính" },
  { key: "familyPressure", label: "Gia đình" },
  { key: "socialPressure", label: "Bạn bè & Tình cảm" },
  { key: "healthSleepPressure", label: "Sức khỏe & Giấc ngủ" },
  { key: "futurePressure", label: "Định hướng & Tương lai" },
];

export function pressureScore(value) {
  return Number.isInteger(value) && value >= 1 && value <= 5 ? value : null;
}

export function pressureValues(log = {}) {
  return Object.fromEntries(pressureAspects.map(({ key }) => [key, pressureScore(log?.[key])]));
}

export function pressureTone(value) {
  if (value == null) return "slate";
  return value <= 2 ? "emerald" : value <= 3 ? "amber" : "rose";
}

// Each aspect has its own denominator: unassessed values are not zero scores.
export function averagePressures(logs = []) {
  return pressureAspects.map((aspect) => {
    const scores = logs.map((log) => pressureScore(log?.[aspect.key])).filter((value) => value != null);
    return { ...aspect, count: scores.length, average: scores.length
      ? Math.round(scores.reduce((sum, value) => sum + value, 0) / scores.length * 10) / 10 : null };
  });
}
