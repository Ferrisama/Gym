package com.asmitghosh.gym.data

data class EquipmentOption(
    val key: String,
    val name: String,
    val group: String,
)

data class ExerciseOption(
    val key: String,
    val name: String,
    val muscleGroup: String,
    val category: String,
    val equipmentKey: String? = null,
)

object ExerciseCatalog {
    val equipment = listOf(
        EquipmentOption("barbell", "Barbell and plates", "Free weights"),
        EquipmentOption("dumbbells", "Dumbbells", "Free weights"),
        EquipmentOption("bench", "Adjustable bench", "Free weights"),
        EquipmentOption("squat_rack", "Squat rack", "Free weights"),
        EquipmentOption("kettlebells", "Kettlebells", "Free weights"),
        EquipmentOption("cable_machine", "Cable machine", "Machines"),
        EquipmentOption("smith_machine", "Smith machine", "Machines"),
        EquipmentOption("lat_pulldown", "Lat pulldown", "Machines"),
        EquipmentOption("chest_press", "Chest press", "Machines"),
        EquipmentOption("leg_press", "Leg press", "Machines"),
        EquipmentOption("leg_extension", "Leg extension", "Machines"),
        EquipmentOption("leg_curl", "Leg curl", "Machines"),
        EquipmentOption("pull_up_bar", "Pull-up bar", "Stations"),
        EquipmentOption("dip_station", "Dip station", "Stations"),
        EquipmentOption("treadmill", "Treadmill", "Cardio"),
        EquipmentOption("stationary_bike", "Stationary bike", "Cardio"),
        EquipmentOption("rowing_machine", "Rowing machine", "Cardio"),
        EquipmentOption("elliptical", "Elliptical", "Cardio"),
        EquipmentOption("mat", "Exercise mat", "Mobility"),
    )

    val exercises = listOf(
        ExerciseOption("bodyweight_squat", "Bodyweight squat", "Legs", "Strength"),
        ExerciseOption("push_up", "Push-up", "Chest", "Strength"),
        ExerciseOption("lunge", "Lunge", "Legs", "Strength"),
        ExerciseOption("plank", "Plank", "Core", "Strength"),
        ExerciseOption("glute_bridge", "Glute bridge", "Glutes", "Strength"),
        ExerciseOption("back_squat", "Back squat", "Legs", "Strength", "squat_rack"),
        ExerciseOption("front_squat", "Front squat", "Legs", "Strength", "squat_rack"),
        ExerciseOption("deadlift", "Deadlift", "Posterior chain", "Strength", "barbell"),
        ExerciseOption("bench_press", "Bench press", "Chest", "Strength", "bench"),
        ExerciseOption("overhead_press", "Overhead press", "Shoulders", "Strength", "barbell"),
        ExerciseOption("barbell_row", "Barbell row", "Back", "Strength", "barbell"),
        ExerciseOption("hip_thrust", "Hip thrust", "Glutes", "Strength", "barbell"),
        ExerciseOption("dumbbell_bench_press", "Dumbbell bench press", "Chest", "Strength", "dumbbells"),
        ExerciseOption("incline_dumbbell_press", "Incline dumbbell press", "Chest", "Strength", "dumbbells"),
        ExerciseOption("dumbbell_row", "Dumbbell row", "Back", "Strength", "dumbbells"),
        ExerciseOption("lateral_raise", "Lateral raise", "Shoulders", "Strength", "dumbbells"),
        ExerciseOption("biceps_curl", "Biceps curl", "Arms", "Strength", "dumbbells"),
        ExerciseOption("goblet_squat", "Goblet squat", "Legs", "Strength", "dumbbells"),
        ExerciseOption("romanian_deadlift", "Romanian deadlift", "Posterior chain", "Strength", "barbell"),
        ExerciseOption("cable_row", "Seated cable row", "Back", "Strength", "cable_machine"),
        ExerciseOption("cable_fly", "Cable fly", "Chest", "Strength", "cable_machine"),
        ExerciseOption("triceps_pushdown", "Triceps pushdown", "Arms", "Strength", "cable_machine"),
        ExerciseOption("face_pull", "Face pull", "Shoulders", "Strength", "cable_machine"),
        ExerciseOption("lat_pulldown", "Lat pulldown", "Back", "Strength", "lat_pulldown"),
        ExerciseOption("machine_chest_press", "Machine chest press", "Chest", "Strength", "chest_press"),
        ExerciseOption("leg_press", "Leg press", "Legs", "Strength", "leg_press"),
        ExerciseOption("leg_extension", "Leg extension", "Quadriceps", "Strength", "leg_extension"),
        ExerciseOption("leg_curl", "Leg curl", "Hamstrings", "Strength", "leg_curl"),
        ExerciseOption("smith_squat", "Smith machine squat", "Legs", "Strength", "smith_machine"),
        ExerciseOption("pull_up", "Pull-up", "Back", "Strength", "pull_up_bar"),
        ExerciseOption("dip", "Dip", "Chest and arms", "Strength", "dip_station"),
        ExerciseOption("treadmill_running", "Treadmill running", "Cardio", "Cardio", "treadmill"),
        ExerciseOption("stationary_cycling", "Stationary cycling", "Cardio", "Cardio", "stationary_bike"),
        ExerciseOption("indoor_rowing", "Indoor rowing", "Cardio", "Cardio", "rowing_machine"),
        ExerciseOption("elliptical", "Elliptical", "Cardio", "Cardio", "elliptical"),
        ExerciseOption("yoga", "Yoga", "Mobility", "Mobility", "mat"),
        ExerciseOption("stretching", "Stretching", "Mobility", "Mobility", "mat"),
    )

    fun availableExercises(selectedEquipment: Set<String>): List<ExerciseOption> {
        if (selectedEquipment.isEmpty()) return exercises
        return exercises.filter { it.equipmentKey == null || it.equipmentKey in selectedEquipment }
    }
}
