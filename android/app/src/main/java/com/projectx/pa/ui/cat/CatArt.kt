package com.projectx.pa.ui.cat

import androidx.annotation.DrawableRes
import com.projectx.pa.R
import com.projectx.pa.ui.theme.MascotState

/** The five picture layers of one pose, in the order the brand says to draw them. */
class CatArt(
    @param:DrawableRes val rim: Int,
    @param:DrawableRes val cat: Int,
    @param:DrawableRes val detail: Int,
    @param:DrawableRes val marks: Int,
    @param:DrawableRes val muted: Int,
)

// Each pose is listed by name, so a missing picture stops the build instead of the app.
fun catArt(pose: MascotState): CatArt = when (pose) {
    MascotState.IDLE -> CatArt(
        R.drawable.cat_idle_rim,
        R.drawable.cat_idle_cat,
        R.drawable.cat_idle_detail,
        R.drawable.cat_idle_marks,
        R.drawable.cat_idle_muted,
    )
    MascotState.LISTENING -> CatArt(
        R.drawable.cat_listening_rim,
        R.drawable.cat_listening_cat,
        R.drawable.cat_listening_detail,
        R.drawable.cat_listening_marks,
        R.drawable.cat_listening_muted,
    )
    MascotState.THINKING -> CatArt(
        R.drawable.cat_thinking_rim,
        R.drawable.cat_thinking_cat,
        R.drawable.cat_thinking_detail,
        R.drawable.cat_thinking_marks,
        R.drawable.cat_thinking_muted,
    )
    MascotState.SPEAKING -> CatArt(
        R.drawable.cat_speaking_rim,
        R.drawable.cat_speaking_cat,
        R.drawable.cat_speaking_detail,
        R.drawable.cat_speaking_marks,
        R.drawable.cat_speaking_muted,
    )
    MascotState.SUCCESS -> CatArt(
        R.drawable.cat_success_rim,
        R.drawable.cat_success_cat,
        R.drawable.cat_success_detail,
        R.drawable.cat_success_marks,
        R.drawable.cat_success_muted,
    )
    MascotState.ERROR -> CatArt(
        R.drawable.cat_error_rim,
        R.drawable.cat_error_cat,
        R.drawable.cat_error_detail,
        R.drawable.cat_error_marks,
        R.drawable.cat_error_muted,
    )
    MascotState.SLEEPING -> CatArt(
        R.drawable.cat_sleeping_rim,
        R.drawable.cat_sleeping_cat,
        R.drawable.cat_sleeping_detail,
        R.drawable.cat_sleeping_marks,
        R.drawable.cat_sleeping_muted,
    )
    MascotState.EXCITED -> CatArt(
        R.drawable.cat_excited_rim,
        R.drawable.cat_excited_cat,
        R.drawable.cat_excited_detail,
        R.drawable.cat_excited_marks,
        R.drawable.cat_excited_muted,
    )
    MascotState.WORKING -> CatArt(
        R.drawable.cat_working_rim,
        R.drawable.cat_working_cat,
        R.drawable.cat_working_detail,
        R.drawable.cat_working_marks,
        R.drawable.cat_working_muted,
    )
    MascotState.OFFLINE -> CatArt(
        R.drawable.cat_offline_rim,
        R.drawable.cat_offline_cat,
        R.drawable.cat_offline_detail,
        R.drawable.cat_offline_marks,
        R.drawable.cat_offline_muted,
    )
}
