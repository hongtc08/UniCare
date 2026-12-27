import axiosClient from "./axiosClient";

const dass = "/mental-health/dass21";
const mood = "/mental-health/mood-logs";

function read(response, valid) {
  if (response?.success !== true || !valid(response.data)) {
    throw new Error(response?.message || "Máy chủ trả về dữ liệu không hợp lệ.");
  }
  return response.data;
}

export const mentalHealthApi = {
  async questionnaire(signal) {
    const data = read(await axiosClient.get(`${dass}/questions`, { signal }),
      (value) => Array.isArray(value?.questions) && Array.isArray(value?.options));
    const questions = [...data.questions].sort((a, b) => a.questionNumber - b.questionNumber);
    const options = [...data.options].sort((a, b) => a.score - b.score);
    if (questions.length !== 21 || !questions.every((q, index) => q.questionNumber === index + 1 && q.content) ||
        options.length !== 4 || !options.every((option, index) => option.score === index && option.label)) {
      throw new Error("Bộ câu hỏi DASS-21 chưa đầy đủ. Vui lòng thử lại.");
    }
    return { ...data, questions, options };
  },
  async submit(answers) {
    return read(await axiosClient.post(dass, { answers }), (value) => value?.id != null);
  },
  async dassHistory(signal) {
    return read(await axiosClient.get(`${dass}/history`, { signal }), (value) => Array.isArray(value?.scoreTrend));
  },
  async result(id, signal) {
    return read(await axiosClient.get(`${dass}/${encodeURIComponent(id)}`, { signal }), (value) => value?.id != null);
  },
  async reanalyze(id) {
    return read(await axiosClient.post(`${dass}/${encodeURIComponent(id)}/reanalyze`), (value) => value?.id != null);
  },
  async moodHistory(period, date, signal) {
    return read(await axiosClient.get(mood, { params: { period, date }, signal }), (value) => Array.isArray(value?.logs));
  },
  async saveMood({ id, moodLevel, notes, studyPressure = null, financialPressure = null, familyPressure = null, socialPressure = null, healthSleepPressure = null, futurePressure = null }) {
    const pressures = { studyPressure, financialPressure, familyPressure, socialPressure, healthSleepPressure, futurePressure };
    if (Object.values(pressures).some((value) => value != null && (!Number.isInteger(value) || value < 1 || value > 5))) {
      throw new Error("Điểm áp lực phải là số nguyên từ 1 đến 5 hoặc để trống.");
    }
    const payload = { moodLevel, notes: (notes ?? "").trim(), ...pressures };
    const response = id == null
      ? await axiosClient.post(mood, payload)
      : await axiosClient.put(`${mood}/${encodeURIComponent(id)}`, payload);
    return read(response, (value) => value?.id != null);
  },
};
