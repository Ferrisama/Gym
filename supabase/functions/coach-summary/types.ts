export interface CoachPeriodStats {
  days: number;
  caloriesConsumedKcal: number;
  caloriesBurnedKcal: number;
  proteinG: number;
  trainingMinutes: number;
  workoutCount: number;
}

export interface CoachExerciseProgress {
  exerciseName: string;
  latestWeightKg: number | null;
  previousWeightKg: number | null;
}

export interface CoachRequest {
  generatedOn: string;
  activeGoal: string | null;
  week: CoachPeriodStats;
  month: CoachPeriodStats;
  recentProgress: CoachExerciseProgress[];
}

export interface CoachSummary {
  weeklySummary: string;
  monthlySummary: string;
  readiness: string;
  suggestions: string[];
  cautions: string[];
}
