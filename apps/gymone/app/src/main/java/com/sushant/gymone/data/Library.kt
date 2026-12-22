package com.sushant.gymone.data

enum class Part(val label: String) { CHEST("Chest"), BACK("Back"), SHOULDERS("Shoulders"), BICEPS("Biceps"), TRICEPS("Triceps"), LEGS("Legs"), CORE("Core") }

enum class Equip(val label: String) { NONE("No equipment"), BARBELL("Barbell"), DUMBBELL("Dumbbell"), CABLE("Cable"), MACHINE("Machine"), BARS("Bars") }

/** What a set records: weight and reps, reps only, or seconds. */
enum class Kind { WEIGHT, REPS, TIME }

data class Exercise(
    val id: String, val name: String, val part: Part, val equip: Equip, val kind: Kind,
    val primary: List<String>, val secondary: List<String>,
    val sets: Int, val min: Int, val max: Int, val heavy: Boolean,
    val swaps: List<String>, val home: String?, val tips: List<String>,
) {
    /** Smallest sensible weight jump for this equipment. */
    val step: Double get() = if (equip == Equip.DUMBBELL) 2.0 else 2.5
    val startWeight: Double get() = when (equip) { Equip.BARBELL -> 20.0; Equip.DUMBBELL -> 6.0; Equip.CABLE -> 10.0; Equip.MACHINE -> 20.0; else -> 0.0 }
}

data class WarmMove(val id: String, val name: String)

data class PlanSeed(val day: Int, val exercise: String)

/** The approved exercise list (65), the warm-up moves and the starting 6-day plan. Text is English only (his choice). */
object Library {
    val all: List<Exercise> = listOf(
        Exercise(
            "barbell_bench_press", "Barbell bench press", Part.CHEST, Equip.BARBELL, Kind.WEIGHT, listOf("Chest"), listOf("Front shoulders", "Triceps"),
            3, 6, 8, true, listOf("flat_dumbbell_press", "push_up", "chest_dip"), "push_up",
            listOf("Plant your feet and keep your shoulder blades pulled together.",
                "Lower the bar slowly to the middle of your chest.",
                "Breathe out and push up. Keep your wrists straight."),
        ),
        Exercise(
            "incline_dumbbell_press", "Incline dumbbell press", Part.CHEST, Equip.DUMBBELL, Kind.WEIGHT, listOf("Upper chest"), listOf("Front shoulders", "Triceps"),
            3, 8, 10, false, listOf("incline_barbell_press", "decline_push_up", "dumbbell_fly"), "decline_push_up",
            listOf("Set the bench to about 30 degrees.",
                "Lower the dumbbells beside your upper chest.",
                "Push up and slightly in. Do not bang them together."),
        ),
        Exercise(
            "cable_fly", "Cable fly", Part.CHEST, Equip.CABLE, Kind.WEIGHT, listOf("Chest"), listOf("Front shoulders"),
            3, 12, 12, false, listOf("dumbbell_fly", "push_up"), "push_up",
            listOf("Keep a small bend in your elbows the whole time.",
                "Bring your hands together in front of your chest and squeeze.",
                "Open slowly until you feel a stretch."),
        ),
        Exercise(
            "seated_dumbbell_press", "Seated dumbbell shoulder press", Part.SHOULDERS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Shoulders"), listOf("Triceps"),
            3, 8, 10, false, listOf("overhead_barbell_press", "pike_push_up"), "pike_push_up",
            listOf("Keep your back against the bench and your ribs down.",
                "Start with the dumbbells at ear height.",
                "Push up without locking your elbows hard."),
        ),
        Exercise(
            "dumbbell_lateral_raise", "Dumbbell lateral raise", Part.SHOULDERS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Side shoulders"), listOf("Upper back"),
            3, 12, 15, false, listOf("cable_lateral_raise", "pike_push_up"), "pike_push_up",
            listOf("Lift with your elbows, not your hands.",
                "Stop at shoulder height.",
                "Lower slowly. Do not swing your body."),
        ),
        Exercise(
            "rope_pushdown", "Rope pushdown", Part.TRICEPS, Equip.CABLE, Kind.WEIGHT, listOf("Triceps"), listOf("Forearms"),
            3, 10, 12, false, listOf("overhead_dumbbell_extension", "close_grip_bench", "skull_crusher"), "diamond_push_up",
            listOf("Keep your elbows close to your sides.",
                "Push down and pull the rope apart at the bottom.",
                "Return slowly, about 2 seconds."),
        ),
        Exercise(
            "lat_pulldown", "Lat pulldown", Part.BACK, Equip.MACHINE, Kind.WEIGHT, listOf("Lats"), listOf("Biceps", "Upper back"),
            3, 8, 10, false, listOf("pull_up", "close_grip_pulldown", "one_arm_dumbbell_row"), "reverse_snow_angel",
            listOf("Lean back slightly and keep your chest up.",
                "Pull the bar to your upper chest with your elbows.",
                "Let it rise slowly until your arms are straight."),
        ),
        Exercise(
            "barbell_row", "Barbell row", Part.BACK, Equip.BARBELL, Kind.WEIGHT, listOf("Upper back", "Lats"), listOf("Biceps", "Lower back"),
            3, 6, 8, true, listOf("one_arm_dumbbell_row", "chest_supported_row", "seated_cable_row"), "superman",
            listOf("Bend at your hips and keep your back flat.",
                "Pull the bar to your belly button.",
                "Lower it with control. Do not stand up to help."),
        ),
        Exercise(
            "seated_cable_row", "Seated cable row", Part.BACK, Equip.CABLE, Kind.WEIGHT, listOf("Upper back", "Lats"), listOf("Biceps"),
            3, 10, 12, false, listOf("chest_supported_row", "one_arm_dumbbell_row"), "superman",
            listOf("Sit tall with your knees slightly bent.",
                "Pull the handle to your stomach and squeeze your back.",
                "Reach forward slowly without rounding your back."),
        ),
        Exercise(
            "face_pull", "Face pull", Part.SHOULDERS, Equip.CABLE, Kind.WEIGHT, listOf("Rear shoulders"), listOf("Upper back"),
            3, 12, 15, false, listOf("rear_delt_raise"), "reverse_snow_angel",
            listOf("Set the cable at face height.",
                "Pull towards your forehead with your elbows high.",
                "Squeeze your shoulder blades, then return slowly."),
        ),
        Exercise(
            "barbell_curl", "Barbell curl", Part.BICEPS, Equip.BARBELL, Kind.WEIGHT, listOf("Biceps"), listOf("Forearms"),
            3, 8, 10, false, listOf("dumbbell_curl", "cable_curl"), null,
            listOf("Keep your elbows still beside your body.",
                "Curl up without leaning back.",
                "Lower slowly until your arms are straight."),
        ),
        Exercise(
            "hammer_curl", "Hammer curl", Part.BICEPS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Biceps", "Forearms"), emptyList(),
            3, 10, 12, false, listOf("rope_hammer_curl", "dumbbell_curl"), null,
            listOf("Hold the dumbbells with your thumbs up.",
                "Curl without moving your elbows.",
                "Lower slowly on both sides."),
        ),
        Exercise(
            "squat", "Squat", Part.LEGS, Equip.BARBELL, Kind.WEIGHT, listOf("Quads", "Glutes"), listOf("Hamstrings", "Core"),
            3, 6, 8, true, listOf("leg_press", "goblet_squat"), "bodyweight_squat",
            listOf("Keep your chest up and your heels on the floor.",
                "Sit down until your thighs are level with the floor.",
                "Push up through the middle of your feet."),
        ),
        Exercise(
            "romanian_deadlift", "Romanian deadlift", Part.LEGS, Equip.BARBELL, Kind.WEIGHT, listOf("Hamstrings", "Glutes"), listOf("Lower back"),
            3, 8, 10, true, listOf("dumbbell_romanian_deadlift", "leg_curl"), "glute_bridge",
            listOf("Push your hips back and keep a small bend in your knees.",
                "Keep the bar close to your legs and your back flat.",
                "Stop when you feel a stretch, then stand tall."),
        ),
        Exercise(
            "leg_press", "Leg press", Part.LEGS, Equip.MACHINE, Kind.WEIGHT, listOf("Quads", "Glutes"), listOf("Hamstrings"),
            3, 10, 12, true, listOf("goblet_squat", "squat"), "bodyweight_squat",
            listOf("Keep your lower back on the pad.",
                "Lower until your knees are at about 90 degrees.",
                "Push through your heels. Do not lock your knees."),
        ),
        Exercise(
            "leg_curl", "Leg curl", Part.LEGS, Equip.MACHINE, Kind.WEIGHT, listOf("Hamstrings"), listOf("Calves"),
            3, 10, 12, false, listOf("dumbbell_romanian_deadlift", "glute_bridge"), "glute_bridge",
            listOf("Line up your knees with the machine joint.",
                "Curl all the way and squeeze.",
                "Return slowly, about 3 seconds."),
        ),
        Exercise(
            "leg_extension", "Leg extension", Part.LEGS, Equip.MACHINE, Kind.WEIGHT, listOf("Quads"), emptyList(),
            3, 12, 15, false, listOf("goblet_squat", "bulgarian_split_squat"), "wall_sit",
            listOf("Sit back and hold the handles.",
                "Straighten your legs and squeeze at the top.",
                "Lower slowly. Do not let the weight drop."),
        ),
        Exercise(
            "standing_calf_raise", "Standing calf raise", Part.LEGS, Equip.MACHINE, Kind.WEIGHT, listOf("Calves"), emptyList(),
            3, 12, 15, false, listOf("calf_press", "single_leg_calf_raise"), "single_leg_calf_raise",
            listOf("Stand on the balls of your feet.",
                "Rise as high as you can and hold for a second.",
                "Lower your heels below the step."),
        ),
        Exercise(
            "incline_barbell_press", "Incline barbell press", Part.CHEST, Equip.BARBELL, Kind.WEIGHT, listOf("Upper chest"), listOf("Front shoulders", "Triceps"),
            3, 6, 8, true, listOf("incline_dumbbell_press", "decline_push_up"), "decline_push_up",
            listOf("Set the bench to about 30 degrees.",
                "Lower the bar to your upper chest.",
                "Push up in a straight line and keep your feet planted."),
        ),
        Exercise(
            "pull_up", "Pull-up", Part.BACK, Equip.BARS, Kind.REPS, listOf("Lats"), listOf("Biceps", "Upper back"),
            3, 0, 0, false, listOf("lat_pulldown", "close_grip_pulldown"), "superman",
            listOf("Hang with straight arms and tight shoulders.",
                "Pull your chest towards the bar.",
                "Lower all the way down with control."),
        ),
        Exercise(
            "one_arm_dumbbell_row", "One-arm dumbbell row", Part.BACK, Equip.DUMBBELL, Kind.WEIGHT, listOf("Lats", "Upper back"), listOf("Biceps"),
            3, 8, 10, false, listOf("seated_cable_row", "chest_supported_row"), "superman",
            listOf("Rest one hand and knee on the bench with a flat back.",
                "Pull the dumbbell to your hip.",
                "Lower it slowly. Keep your shoulders level."),
        ),
        Exercise(
            "cable_lateral_raise", "Cable lateral raise", Part.SHOULDERS, Equip.CABLE, Kind.WEIGHT, listOf("Side shoulders"), listOf("Upper back"),
            3, 12, 15, false, listOf("dumbbell_lateral_raise"), "pike_push_up",
            listOf("Stand sideways to the low cable.",
                "Lift your arm out to shoulder height.",
                "Lower slowly and keep the cable tight."),
        ),
        Exercise(
            "incline_dumbbell_curl", "Incline dumbbell curl", Part.BICEPS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Biceps"), listOf("Forearms"),
            3, 10, 10, false, listOf("cable_curl", "concentration_curl"), null,
            listOf("Lie back on a bench set to about 60 degrees.",
                "Let your arms hang straight behind you.",
                "Curl without moving your elbows forward."),
        ),
        Exercise(
            "overhead_cable_extension", "Overhead cable triceps extension", Part.TRICEPS, Equip.CABLE, Kind.WEIGHT, listOf("Triceps"), emptyList(),
            3, 10, 10, false, listOf("overhead_dumbbell_extension", "skull_crusher"), "diamond_push_up",
            listOf("Face away from the cable and lean forward a little.",
                "Keep your elbows beside your head.",
                "Straighten your arms fully, then return slowly."),
        ),
        Exercise(
            "overhead_barbell_press", "Overhead barbell press", Part.SHOULDERS, Equip.BARBELL, Kind.WEIGHT, listOf("Shoulders"), listOf("Triceps", "Core"),
            3, 6, 8, true, listOf("seated_dumbbell_press", "pike_push_up"), "pike_push_up",
            listOf("Squeeze your glutes and keep your ribs down.",
                "Push the bar straight up past your face.",
                "Bring it back to your collarbone with control."),
        ),
        Exercise(
            "preacher_curl", "Preacher curl", Part.BICEPS, Equip.BARBELL, Kind.WEIGHT, listOf("Biceps"), listOf("Forearms"),
            3, 8, 10, false, listOf("concentration_curl", "cable_curl"), null,
            listOf("Keep your upper arms flat on the pad.",
                "Curl up and squeeze.",
                "Lower almost to straight. Do not drop the weight."),
        ),
        Exercise(
            "skull_crusher", "Skull crusher", Part.TRICEPS, Equip.BARBELL, Kind.WEIGHT, listOf("Triceps"), emptyList(),
            3, 8, 10, false, listOf("overhead_dumbbell_extension", "close_grip_bench"), "diamond_push_up",
            listOf("Lie down and point your elbows to the ceiling.",
                "Lower the bar slowly towards your forehead.",
                "Straighten your arms. Only the forearms move."),
        ),
        Exercise(
            "cable_curl", "Cable curl", Part.BICEPS, Equip.CABLE, Kind.WEIGHT, listOf("Biceps"), listOf("Forearms"),
            3, 12, 12, false, listOf("dumbbell_curl", "concentration_curl"), null,
            listOf("Stand close to the low cable.",
                "Curl up with your elbows still.",
                "Return slowly and keep the cable tight."),
        ),
        Exercise(
            "straight_bar_pushdown", "Straight-bar pushdown", Part.TRICEPS, Equip.CABLE, Kind.WEIGHT, listOf("Triceps"), listOf("Forearms"),
            3, 12, 12, false, listOf("overhead_dumbbell_extension", "close_grip_bench", "skull_crusher"), "diamond_push_up",
            listOf("Keep your elbows close to your sides. Only the forearms move.",
                "Push down until your arms are straight and squeeze for a moment.",
                "Breathe out going down. Return slowly, about 2 seconds."),
        ),
        Exercise(
            "bulgarian_split_squat", "Bulgarian split squat", Part.LEGS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Quads", "Glutes"), listOf("Hamstrings"),
            3, 8, 10, false, listOf("walking_lunge", "reverse_lunge"), "reverse_lunge",
            listOf("Put your back foot on a bench.",
                "Go straight down until your front thigh is level.",
                "Push up through your front heel."),
        ),
        Exercise(
            "hip_thrust", "Hip thrust", Part.LEGS, Equip.BARBELL, Kind.WEIGHT, listOf("Glutes"), listOf("Hamstrings"),
            3, 8, 10, true, listOf("glute_bridge", "dumbbell_romanian_deadlift"), "glute_bridge",
            listOf("Rest your upper back on the bench and use a pad on the bar.",
                "Lift your hips until your body is straight.",
                "Squeeze your glutes at the top, then lower slowly."),
        ),
        Exercise(
            "flat_dumbbell_press", "Flat dumbbell press", Part.CHEST, Equip.DUMBBELL, Kind.WEIGHT, listOf("Chest"), listOf("Front shoulders", "Triceps"),
            3, 8, 10, false, listOf("barbell_bench_press", "push_up"), "push_up",
            listOf("Keep your shoulder blades pulled together.",
                "Lower the dumbbells beside your chest.",
                "Push up in a small curve."),
        ),
        Exercise(
            "close_grip_pulldown", "Close-grip pulldown", Part.BACK, Equip.MACHINE, Kind.WEIGHT, listOf("Lats"), listOf("Biceps"),
            3, 10, 12, false, listOf("pull_up", "seated_cable_row"), "reverse_snow_angel",
            listOf("Use the close handle and sit tall.",
                "Pull the handle to your upper chest.",
                "Let it rise slowly for a full stretch."),
        ),
        Exercise(
            "hanging_leg_raise", "Hanging leg raise", Part.CORE, Equip.BARS, Kind.REPS, listOf("Abs"), listOf("Hip flexors"),
            3, 10, 15, false, listOf("cable_crunch", "lying_leg_raise"), "lying_leg_raise",
            listOf("Hang still with straight arms.",
                "Lift your legs without swinging.",
                "Lower them slowly. Bend your knees if it is too hard."),
        ),
        Exercise(
            "dumbbell_fly", "Dumbbell fly", Part.CHEST, Equip.DUMBBELL, Kind.WEIGHT, listOf("Chest"), listOf("Front shoulders"),
            3, 10, 12, false, listOf("cable_fly", "push_up"), "push_up",
            listOf("Keep a small bend in your elbows.",
                "Open your arms wide until you feel a stretch.",
                "Close them like hugging a tree."),
        ),
        Exercise(
            "push_up", "Push-up", Part.CHEST, Equip.NONE, Kind.REPS, listOf("Chest"), listOf("Triceps", "Front shoulders", "Core"),
            3, 10, 15, false, listOf("decline_push_up", "diamond_push_up"), "push_up",
            listOf("Keep your body in one straight line.",
                "Lower until your chest is close to the floor.",
                "Push up without letting your hips drop."),
        ),
        Exercise(
            "chest_dip", "Chest dip", Part.CHEST, Equip.BARS, Kind.REPS, listOf("Chest"), listOf("Triceps", "Front shoulders"),
            3, 8, 12, false, listOf("push_up", "flat_dumbbell_press"), "push_up",
            listOf("Lean forward a little.",
                "Go down until your elbows are at about 90 degrees.",
                "Push up without swinging."),
        ),
        Exercise(
            "chest_supported_row", "Chest-supported dumbbell row", Part.BACK, Equip.DUMBBELL, Kind.WEIGHT, listOf("Upper back", "Lats"), listOf("Biceps"),
            3, 8, 12, false, listOf("seated_cable_row", "one_arm_dumbbell_row"), "superman",
            listOf("Lie face down on an incline bench.",
                "Pull the dumbbells to your hips.",
                "Squeeze your back, then lower slowly."),
        ),
        Exercise(
            "rear_delt_raise", "Bent-over rear delt raise", Part.SHOULDERS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Rear shoulders"), listOf("Upper back"),
            3, 12, 15, false, listOf("face_pull"), "reverse_snow_angel",
            listOf("Bend at your hips with a flat back.",
                "Raise your arms out to the sides.",
                "Lower slowly. Use light weights."),
        ),
        Exercise(
            "dumbbell_curl", "Dumbbell curl", Part.BICEPS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Biceps"), listOf("Forearms"),
            3, 8, 12, false, listOf("barbell_curl", "cable_curl"), null,
            listOf("Stand tall with your elbows at your sides.",
                "Curl and turn your palms up.",
                "Lower slowly until your arms are straight."),
        ),
        Exercise(
            "concentration_curl", "Concentration curl", Part.BICEPS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Biceps"), emptyList(),
            3, 10, 12, false, listOf("cable_curl", "preacher_curl"), null,
            listOf("Sit and rest your elbow on your inner thigh.",
                "Curl up and squeeze for a second.",
                "Lower all the way down."),
        ),
        Exercise(
            "rope_hammer_curl", "Rope hammer curl", Part.BICEPS, Equip.CABLE, Kind.WEIGHT, listOf("Biceps", "Forearms"), emptyList(),
            3, 10, 12, false, listOf("hammer_curl"), null,
            listOf("Hold the rope with your thumbs up.",
                "Curl without moving your elbows.",
                "Return slowly."),
        ),
        Exercise(
            "overhead_dumbbell_extension", "Overhead dumbbell extension", Part.TRICEPS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Triceps"), emptyList(),
            3, 10, 12, false, listOf("overhead_cable_extension", "skull_crusher"), "diamond_push_up",
            listOf("Hold one dumbbell with both hands above your head.",
                "Lower it behind your head with your elbows in.",
                "Straighten your arms fully."),
        ),
        Exercise(
            "close_grip_bench", "Close-grip bench press", Part.TRICEPS, Equip.BARBELL, Kind.WEIGHT, listOf("Triceps"), listOf("Chest", "Front shoulders"),
            3, 8, 10, true, listOf("skull_crusher", "rope_pushdown"), "diamond_push_up",
            listOf("Hold the bar about shoulder width apart.",
                "Lower it to your lower chest with your elbows in.",
                "Push up and straighten your arms."),
        ),
        Exercise(
            "goblet_squat", "Goblet squat", Part.LEGS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Quads", "Glutes"), listOf("Core"),
            3, 10, 12, false, listOf("leg_press", "squat"), "bodyweight_squat",
            listOf("Hold one dumbbell close to your chest.",
                "Sit down between your knees with your chest up.",
                "Push up through your heels."),
        ),
        Exercise(
            "dumbbell_romanian_deadlift", "Dumbbell Romanian deadlift", Part.LEGS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Hamstrings", "Glutes"), listOf("Lower back"),
            3, 10, 12, false, listOf("romanian_deadlift", "leg_curl"), "glute_bridge",
            listOf("Push your hips back and keep your back flat.",
                "Slide the dumbbells down your legs.",
                "Stand up by squeezing your glutes."),
        ),
        Exercise(
            "walking_lunge", "Walking lunge", Part.LEGS, Equip.DUMBBELL, Kind.WEIGHT, listOf("Quads", "Glutes"), listOf("Hamstrings"),
            3, 10, 12, false, listOf("bulgarian_split_squat", "reverse_lunge"), "reverse_lunge",
            listOf("Take a long step and keep your chest up.",
                "Lower until your back knee is near the floor.",
                "Push off your front heel into the next step."),
        ),
        Exercise(
            "glute_bridge", "Glute bridge", Part.LEGS, Equip.NONE, Kind.REPS, listOf("Glutes"), listOf("Hamstrings"),
            3, 12, 20, false, listOf("hip_thrust"), "glute_bridge",
            listOf("Lie on your back with your feet flat on the floor.",
                "Lift your hips until your body is straight.",
                "Squeeze for a second, then lower slowly."),
        ),
        Exercise(
            "calf_press", "Calf press on leg press", Part.LEGS, Equip.MACHINE, Kind.WEIGHT, listOf("Calves"), emptyList(),
            3, 12, 15, false, listOf("standing_calf_raise", "single_leg_calf_raise"), "single_leg_calf_raise",
            listOf("Put the balls of your feet on the edge of the plate.",
                "Push with your toes only.",
                "Let your heels come back for a full stretch."),
        ),
        Exercise(
            "cable_crunch", "Cable crunch", Part.CORE, Equip.CABLE, Kind.WEIGHT, listOf("Abs"), emptyList(),
            3, 12, 15, false, listOf("hanging_leg_raise", "bicycle_crunch"), "bicycle_crunch",
            listOf("Kneel and hold the rope beside your head.",
                "Curl your ribs towards your hips.",
                "Return slowly. Do not pull with your arms."),
        ),
        Exercise(
            "plank", "Plank", Part.CORE, Equip.NONE, Kind.TIME, listOf("Abs"), listOf("Shoulders", "Glutes"),
            3, 45, 45, false, listOf("mountain_climber", "lying_leg_raise"), "plank",
            listOf("Put your elbows under your shoulders.",
                "Keep your body straight and squeeze your glutes.",
                "Breathe slowly and do not let your hips drop."),
        ),
        Exercise(
            "russian_twist", "Russian twist", Part.CORE, Equip.NONE, Kind.REPS, listOf("Side abs"), listOf("Abs"),
            3, 16, 24, false, listOf("bicycle_crunch"), "russian_twist",
            listOf("Sit and lean back with a straight back.",
                "Turn your chest from side to side.",
                "Move slowly. Count each side as one rep."),
        ),
        Exercise(
            "pike_push_up", "Pike push-up", Part.SHOULDERS, Equip.NONE, Kind.REPS, listOf("Shoulders"), listOf("Triceps"),
            3, 8, 12, false, listOf("seated_dumbbell_press"), "pike_push_up",
            listOf("Lift your hips high so your body makes a V.",
                "Lower your head towards the floor.",
                "Push back up until your arms are straight."),
        ),
        Exercise(
            "diamond_push_up", "Diamond push-up", Part.TRICEPS, Equip.NONE, Kind.REPS, listOf("Triceps"), listOf("Chest"),
            3, 8, 12, false, listOf("push_up", "close_grip_bench"), "diamond_push_up",
            listOf("Put your hands together under your chest.",
                "Keep your elbows close to your body.",
                "Push up in a straight line."),
        ),
        Exercise(
            "decline_push_up", "Decline push-up", Part.CHEST, Equip.NONE, Kind.REPS, listOf("Upper chest"), listOf("Triceps", "Front shoulders"),
            3, 8, 15, false, listOf("push_up", "incline_dumbbell_press"), "decline_push_up",
            listOf("Put your feet on a bed or a chair.",
                "Keep your body straight.",
                "Lower your chest slowly, then push up."),
        ),
        Exercise(
            "superman", "Superman", Part.BACK, Equip.NONE, Kind.REPS, listOf("Lower back"), listOf("Glutes", "Upper back"),
            3, 12, 15, false, listOf("reverse_snow_angel"), "superman",
            listOf("Lie face down with your arms in front.",
                "Lift your chest, arms and legs together.",
                "Hold for a second, then lower slowly."),
        ),
        Exercise(
            "reverse_snow_angel", "Reverse snow angel", Part.BACK, Equip.NONE, Kind.REPS, listOf("Upper back"), listOf("Rear shoulders"),
            3, 10, 15, false, listOf("superman", "face_pull"), "reverse_snow_angel",
            listOf("Lie face down and lift your hands off the floor.",
                "Sweep your arms from your hips to above your head.",
                "Keep your hands off the floor the whole time."),
        ),
        Exercise(
            "bodyweight_squat", "Bodyweight squat", Part.LEGS, Equip.NONE, Kind.REPS, listOf("Quads", "Glutes"), listOf("Hamstrings"),
            3, 15, 20, false, listOf("goblet_squat", "wall_sit"), "bodyweight_squat",
            listOf("Keep your chest up and your heels down.",
                "Sit back until your thighs are level.",
                "Stand up and squeeze your glutes."),
        ),
        Exercise(
            "reverse_lunge", "Reverse lunge", Part.LEGS, Equip.NONE, Kind.REPS, listOf("Quads", "Glutes"), listOf("Hamstrings"),
            3, 10, 15, false, listOf("walking_lunge", "bulgarian_split_squat"), "reverse_lunge",
            listOf("Step back and lower your back knee.",
                "Keep your front knee above your ankle.",
                "Push through your front heel to stand."),
        ),
        Exercise(
            "wall_sit", "Wall sit", Part.LEGS, Equip.NONE, Kind.TIME, listOf("Quads"), listOf("Glutes"),
            3, 40, 40, false, listOf("bodyweight_squat"), "wall_sit",
            listOf("Lean your back flat on a wall.",
                "Slide down until your knees are at 90 degrees.",
                "Hold and keep breathing."),
        ),
        Exercise(
            "single_leg_calf_raise", "Single-leg calf raise", Part.LEGS, Equip.NONE, Kind.REPS, listOf("Calves"), emptyList(),
            3, 12, 20, false, listOf("standing_calf_raise"), "single_leg_calf_raise",
            listOf("Hold a wall for balance.",
                "Rise high on one foot and pause.",
                "Lower slowly, then change legs."),
        ),
        Exercise(
            "lying_leg_raise", "Lying leg raise", Part.CORE, Equip.NONE, Kind.REPS, listOf("Abs"), listOf("Hip flexors"),
            3, 10, 15, false, listOf("hanging_leg_raise", "plank"), "lying_leg_raise",
            listOf("Press your lower back into the floor.",
                "Lift your legs until they point up.",
                "Lower slowly without touching the floor."),
        ),
        Exercise(
            "bicycle_crunch", "Bicycle crunch", Part.CORE, Equip.NONE, Kind.REPS, listOf("Abs", "Side abs"), emptyList(),
            3, 16, 24, false, listOf("russian_twist", "cable_crunch"), "bicycle_crunch",
            listOf("Bring your elbow towards the opposite knee.",
                "Straighten the other leg.",
                "Move slowly. Do not pull your neck."),
        ),
        Exercise(
            "mountain_climber", "Mountain climber", Part.CORE, Equip.NONE, Kind.REPS, listOf("Abs"), listOf("Shoulders", "Quads"),
            3, 20, 30, false, listOf("plank"), "mountain_climber",
            listOf("Start in a high push-up position.",
                "Drive your knees to your chest one by one.",
                "Keep your hips low."),
        ),
        Exercise(
            "burpee", "Burpee", Part.CORE, Equip.NONE, Kind.REPS, listOf("Full body"), emptyList(),
            3, 8, 12, false, listOf("mountain_climber"), "burpee",
            listOf("Squat down and jump your feet back.",
                "Do a push-up, then jump your feet in.",
                "Jump up with your arms high."),
        ),
    )
    private val byId = all.associateBy { it.id }
    operator fun get(id: String): Exercise = byId[id] ?: all.first()
    fun has(id: String) = id in byId

    val warmUpper = listOf(WarmMove("arm_circles", "arm circles"), WarmMove("arm_swings", "arm swings"), WarmMove("push_up", "push-ups"), WarmMove("torso_twists", "torso twists"))
    val warmLower = listOf(WarmMove("marching", "marching in place"), WarmMove("leg_swings", "leg swings"), WarmMove("hip_circles", "hip circles"), WarmMove("bodyweight_squat", "bodyweight squats"))
    val warmPull = listOf(WarmMove("marching", "marching in place"), WarmMove("shoulder_rolls", "shoulder rolls"), WarmMove("arm_circles", "arm circles"), WarmMove("torso_twists", "torso twists"))

    /** Day 1 = Monday … 7 = Sunday. */
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val planTitles = mapOf(1 to "Push", 2 to "Pull", 3 to "Legs", 4 to "Upper", 5 to "Shoulders and arms", 6 to "Full body", 7 to "Rest")

    /** The day's name; an emptied day is a rest day, and exercises put on Sunday make an extra day. */
    fun title(day: Int, hasExercises: Boolean): String = when {
        !hasExercises -> "Rest"
        day == Logic.SUNDAY -> "Extra"
        else -> planTitles[day].orEmpty()
    }

    /** "Chest, shoulders and triceps"; a day that is all legs names the leg muscles instead. */
    fun muscles(ids: List<String>): String {
        val ex = ids.map { get(it) }
        val parts = ex.map { it.part }.distinct()
        val names = if (parts.size == 1) ex.flatMap { it.primary }.distinct().take(MAX_NAMES) else parts.take(MAX_NAMES).map { it.label }
        return names.mapIndexed { i, n -> if (i == 0) n else n.lowercase() }.let { if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString() + " and " + it.last() }
    }
    private const val MAX_NAMES = 5

    val plan: Map<Int, List<String>> = mapOf(
        1 to listOf("barbell_bench_press", "incline_dumbbell_press", "cable_fly", "seated_dumbbell_press", "dumbbell_lateral_raise", "rope_pushdown"),
        2 to listOf("lat_pulldown", "barbell_row", "seated_cable_row", "face_pull", "barbell_curl", "hammer_curl"),
        3 to listOf("squat", "romanian_deadlift", "leg_press", "leg_curl", "leg_extension", "standing_calf_raise"),
        4 to listOf("incline_barbell_press", "pull_up", "one_arm_dumbbell_row", "cable_lateral_raise", "incline_dumbbell_curl", "overhead_cable_extension"),
        5 to listOf("overhead_barbell_press", "dumbbell_lateral_raise", "preacher_curl", "skull_crusher", "cable_curl", "straight_bar_pushdown"),
        6 to listOf("bulgarian_split_squat", "hip_thrust", "leg_curl", "flat_dumbbell_press", "close_grip_pulldown", "hanging_leg_raise"),
    )
}
