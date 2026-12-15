// Coverage follows the dashboard definition: students with declared insurance / total students.
export function insuranceCoverageByFaculty(row) {
  const { declaredCount, totalStudents } = row;
  if (!Number.isFinite(declaredCount) || !Number.isFinite(totalStudents) ||
      declaredCount < 0 || totalStudents < 0 || declaredCount > totalStudents) return null;
  return totalStudents === 0 ? 0 : declaredCount / totalStudents * 100;
}
