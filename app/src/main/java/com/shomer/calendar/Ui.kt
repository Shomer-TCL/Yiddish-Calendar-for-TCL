package com.shomer.calendar

import android.content.Context
import java.util.Locale

/** App language is independent of the system locale and calendar grid direction. */
enum class AppLanguage(val tag: String, val display: String, val rtl: Boolean) {
    ENGLISH("en-US", "English", false),
    HEBREW("he", "עברית", true),
    YIDDISH("yi", "אידיש", true);

    val locale: Locale get() = Locale.forLanguageTag(tag)
}

/**
 * Each language has explicit keyed resources. Using distinct resource IDs avoids platform-dependent
 * locale fallback (notably Hebrew iw/he and Yiddish ji/yi on older Android builds). The phone's
 * system language cannot silently choose a different label. No raw English-string lookup.
 */
object Ui {
    fun text(context: Context, language: AppLanguage, id: Int, vararg args: Any): String {
        val resource = when (language) {
            AppLanguage.ENGLISH -> id
            AppLanguage.HEBREW -> translated(id, true)
            AppLanguage.YIDDISH -> translated(id, false)
        }
        val pattern = context.resources.getString(resource)
        return if (args.isEmpty()) pattern else String.format(language.locale, pattern, *args)
    }

    private fun translated(id: Int, hebrew: Boolean): Int = when (id) {
        R.string.app_name -> if (hebrew) R.string.he_app_name else R.string.yi_app_name
        R.string.sk_menu -> if (hebrew) R.string.he_sk_menu else R.string.yi_sk_menu
        R.string.sk_open -> if (hebrew) R.string.he_sk_open else R.string.yi_sk_open
        R.string.sk_add -> if (hebrew) R.string.he_sk_add else R.string.yi_sk_add
        R.string.sk_back -> if (hebrew) R.string.he_sk_back else R.string.yi_sk_back
        R.string.sk_save -> if (hebrew) R.string.he_sk_save else R.string.yi_sk_save
        R.string.sk_change -> if (hebrew) R.string.he_sk_change else R.string.yi_sk_change
        R.string.sk_edit -> if (hebrew) R.string.he_sk_edit else R.string.yi_sk_edit
        R.string.sk_select -> if (hebrew) R.string.he_sk_select else R.string.yi_sk_select
        R.string.sk_go -> if (hebrew) R.string.he_sk_go else R.string.yi_sk_go
        R.string.sk_delete -> if (hebrew) R.string.he_sk_delete else R.string.yi_sk_delete
        R.string.sk_close -> if (hebrew) R.string.he_sk_close else R.string.yi_sk_close
        R.string.settings -> if (hebrew) R.string.he_settings else R.string.yi_settings
        R.string.new_event -> if (hebrew) R.string.he_new_event else R.string.yi_new_event
        R.string.events -> if (hebrew) R.string.he_events else R.string.yi_events
        R.string.l_today -> if (hebrew) R.string.he_l_today else R.string.yi_l_today
        R.string.l_go_to_date -> if (hebrew) R.string.he_l_go_to_date else R.string.yi_l_go_to_date
        R.string.l_add_event -> if (hebrew) R.string.he_l_add_event else R.string.yi_l_add_event
        R.string.l_about -> if (hebrew) R.string.he_l_about else R.string.yi_l_about
        R.string.l_delete -> if (hebrew) R.string.he_l_delete else R.string.yi_l_delete
        R.string.l_where -> if (hebrew) R.string.he_l_where else R.string.yi_l_where
        R.string.l_no_events_choose_menu_add_event -> if (hebrew) R.string.he_l_no_events_choose_menu_add_event else R.string.yi_l_no_events_choose_menu_add_event
        R.string.l_no_events -> if (hebrew) R.string.he_l_no_events else R.string.yi_l_no_events
        R.string.l_some_events_could_not_be_loaded -> if (hebrew) R.string.he_l_some_events_could_not_be_loaded else R.string.yi_l_some_events_could_not_be_loaded
        R.string.l_press_menu_then_add_event -> if (hebrew) R.string.he_l_press_menu_then_add_event else R.string.yi_l_press_menu_then_add_event
        R.string.l_saved -> if (hebrew) R.string.he_l_saved else R.string.yi_l_saved
        R.string.l_saved_on_this_phone_only_no_reminders -> if (hebrew) R.string.he_l_saved_on_this_phone_only_no_reminders else R.string.yi_l_saved_on_this_phone_only_no_reminders
        R.string.l_saved_but_the_phone_calendar_could_not_set_the_reminder -> if (hebrew) R.string.he_l_saved_but_the_phone_calendar_could_not_set_the_reminder else R.string.yi_l_saved_but_the_phone_calendar_could_not_set_the_reminder
        R.string.l_title -> if (hebrew) R.string.he_l_title else R.string.yi_l_title
        R.string.l_date -> if (hebrew) R.string.he_l_date else R.string.yi_l_date
        R.string.l_time -> if (hebrew) R.string.he_l_time else R.string.yi_l_time
        R.string.l_repeat -> if (hebrew) R.string.he_l_repeat else R.string.yi_l_repeat
        R.string.l_reminder -> if (hebrew) R.string.he_l_reminder else R.string.yi_l_reminder
        R.string.l_all_day -> if (hebrew) R.string.he_l_all_day else R.string.yi_l_all_day
        R.string.l_never -> if (hebrew) R.string.he_l_never else R.string.yi_l_never
        R.string.l_every_day -> if (hebrew) R.string.he_l_every_day else R.string.yi_l_every_day
        R.string.l_every_week -> if (hebrew) R.string.he_l_every_week else R.string.yi_l_every_week
        R.string.l_every_month -> if (hebrew) R.string.he_l_every_month else R.string.yi_l_every_month
        R.string.l_every_year -> if (hebrew) R.string.he_l_every_year else R.string.yi_l_every_year
        R.string.l_none -> if (hebrew) R.string.he_l_none else R.string.yi_l_none
        R.string.l_type_a_title -> if (hebrew) R.string.he_l_type_a_title else R.string.yi_l_type_a_title
        R.string.l_in_israel -> if (hebrew) R.string.he_l_in_israel else R.string.yi_l_in_israel
        R.string.l_show_parsha -> if (hebrew) R.string.he_l_show_parsha else R.string.yi_l_show_parsha
        R.string.l_date_at_nightfall -> if (hebrew) R.string.he_l_date_at_nightfall else R.string.yi_l_date_at_nightfall
        R.string.l_nightfall_place -> if (hebrew) R.string.he_l_nightfall_place else R.string.yi_l_nightfall_place
        R.string.l_use_zmanim_place -> if (hebrew) R.string.he_l_use_zmanim_place else R.string.yi_l_use_zmanim_place
        R.string.l_uses_the_last_saved_place -> if (hebrew) R.string.he_l_uses_the_last_saved_place else R.string.yi_l_uses_the_last_saved_place
        R.string.l_fixed_place -> if (hebrew) R.string.he_l_fixed_place else R.string.yi_l_fixed_place
        R.string.l_brooklyn -> if (hebrew) R.string.he_l_brooklyn else R.string.yi_l_brooklyn
        R.string.l_jerusalem -> if (hebrew) R.string.he_l_jerusalem else R.string.yi_l_jerusalem
        R.string.l_theme -> if (hebrew) R.string.he_l_theme else R.string.yi_l_theme
        R.string.l_direction -> if (hebrew) R.string.he_l_direction else R.string.yi_l_direction
        R.string.l_display -> if (hebrew) R.string.he_l_display else R.string.yi_l_display
        R.string.l_other -> if (hebrew) R.string.he_l_other else R.string.yi_l_other
        R.string.l_save_events_to -> if (hebrew) R.string.he_l_save_events_to else R.string.yi_l_save_events_to
        R.string.l_automatic -> if (hebrew) R.string.he_l_automatic else R.string.yi_l_automatic
        R.string.l_this_phone_only -> if (hebrew) R.string.he_l_this_phone_only else R.string.yi_l_this_phone_only
        R.string.l_use_phone_calendar -> if (hebrew) R.string.he_l_use_phone_calendar else R.string.yi_l_use_phone_calendar
        R.string.l_no_permission_needed -> if (hebrew) R.string.he_l_no_permission_needed else R.string.yi_l_no_permission_needed
        R.string.l_requires_calendar_access -> if (hebrew) R.string.he_l_requires_calendar_access else R.string.yi_l_requires_calendar_access
        R.string.l_on -> if (hebrew) R.string.he_l_on else R.string.yi_l_on
        R.string.l_off -> if (hebrew) R.string.he_l_off else R.string.yi_l_off
        R.string.l_dark -> if (hebrew) R.string.he_l_dark else R.string.yi_l_dark
        R.string.l_light -> if (hebrew) R.string.he_l_light else R.string.yi_l_light
        R.string.l_right_to_left -> if (hebrew) R.string.he_l_right_to_left else R.string.yi_l_right_to_left
        R.string.l_follow_system -> if (hebrew) R.string.he_l_follow_system else R.string.yi_l_follow_system
        R.string.l_shomer_light -> if (hebrew) R.string.he_l_shomer_light else R.string.yi_l_shomer_light
        R.string.l_shomer_dark -> if (hebrew) R.string.he_l_shomer_dark else R.string.yi_l_shomer_dark
        R.string.l_hebrew_months -> if (hebrew) R.string.he_l_hebrew_months else R.string.yi_l_hebrew_months
        R.string.l_off_gregorian_months -> if (hebrew) R.string.he_l_off_gregorian_months else R.string.yi_l_off_gregorian_months
        R.string.l_gregorian_months -> if (hebrew) R.string.he_l_gregorian_months else R.string.yi_l_gregorian_months
        R.string.l_help -> if (hebrew) R.string.he_l_help else R.string.yi_l_help
        R.string.l_days -> if (hebrew) R.string.he_l_days else R.string.yi_l_days
        R.string.l_ok_to_choose -> if (hebrew) R.string.he_l_ok_to_choose else R.string.yi_l_ok_to_choose
        R.string.l_type -> if (hebrew) R.string.he_l_type else R.string.yi_l_type
        R.string.l_zmanim -> if (hebrew) R.string.he_l_zmanim else R.string.yi_l_zmanim
        R.string.l_zmanim_settings -> if (hebrew) R.string.he_l_zmanim_settings else R.string.yi_l_zmanim_settings
        R.string.l_show_on_day_screen -> if (hebrew) R.string.he_l_show_on_day_screen else R.string.yi_l_show_on_day_screen
        R.string.l_place -> if (hebrew) R.string.he_l_place else R.string.yi_l_place
        R.string.l_elevation -> if (hebrew) R.string.he_l_elevation else R.string.yi_l_elevation
        R.string.l_candle_lighting -> if (hebrew) R.string.he_l_candle_lighting else R.string.yi_l_candle_lighting
        R.string.l_havdalah -> if (hebrew) R.string.he_l_havdalah else R.string.yi_l_havdalah
        R.string.l_min_before_sunset -> if (hebrew) R.string.he_l_min_before_sunset else R.string.yi_l_min_before_sunset
        R.string.l_min_after_sunset -> if (hebrew) R.string.he_l_min_after_sunset else R.string.yi_l_min_after_sunset
        R.string.l_nightfall_8_5 -> if (hebrew) R.string.he_l_nightfall_8_5 else R.string.yi_l_nightfall_8_5
        R.string.l_show_place_details -> if (hebrew) R.string.he_l_show_place_details else R.string.yi_l_show_place_details
        R.string.l_display_mode -> if (hebrew) R.string.he_l_display_mode else R.string.yi_l_display_mode
        R.string.l_simple_list -> if (hebrew) R.string.he_l_simple_list else R.string.yi_l_simple_list
        R.string.l_by_time_of_day -> if (hebrew) R.string.he_l_by_time_of_day else R.string.yi_l_by_time_of_day
        R.string.l_show_seconds -> if (hebrew) R.string.he_l_show_seconds else R.string.yi_l_show_seconds
        R.string.l_24_hour_clock -> if (hebrew) R.string.he_l_24_hour_clock else R.string.yi_l_24_hour_clock
        R.string.l_times_shown -> if (hebrew) R.string.he_l_times_shown else R.string.yi_l_times_shown
        R.string.l_show_all -> if (hebrew) R.string.he_l_show_all else R.string.yi_l_show_all
        R.string.l_main_ones_only -> if (hebrew) R.string.he_l_main_ones_only else R.string.yi_l_main_ones_only
        R.string.l_only_on_its_day -> if (hebrew) R.string.he_l_only_on_its_day else R.string.yi_l_only_on_its_day
        R.string.l_city_list -> if (hebrew) R.string.he_l_city_list else R.string.yi_l_city_list
        R.string.l_type_coordinates -> if (hebrew) R.string.he_l_type_coordinates else R.string.yi_l_type_coordinates
        R.string.l_latitude -> if (hebrew) R.string.he_l_latitude else R.string.yi_l_latitude
        R.string.l_longitude -> if (hebrew) R.string.he_l_longitude else R.string.yi_l_longitude
        R.string.l_west_is_minus -> if (hebrew) R.string.he_l_west_is_minus else R.string.yi_l_west_is_minus
        R.string.l_time_zone -> if (hebrew) R.string.he_l_time_zone else R.string.yi_l_time_zone
        R.string.l_phone -> if (hebrew) R.string.he_l_phone else R.string.yi_l_phone
        R.string.l_location -> if (hebrew) R.string.he_l_location else R.string.yi_l_location
        R.string.l_meters_above_sea_level_0_none -> if (hebrew) R.string.he_l_meters_above_sea_level_0_none else R.string.yi_l_meters_above_sea_level_0_none
        R.string.l_no_times_sun_does_not_rise_or_set_here_today_or_all_are_hidden -> if (hebrew) R.string.he_l_no_times_sun_does_not_rise_or_set_here_today_or_all_are_hidden else R.string.yi_l_no_times_sun_does_not_rise_or_set_here_today_or_all_are_hidden
        R.string.l_latitude_90_to_90 -> if (hebrew) R.string.he_l_latitude_90_to_90 else R.string.yi_l_latitude_90_to_90
        R.string.l_longitude_180_to_180 -> if (hebrew) R.string.he_l_longitude_180_to_180 else R.string.yi_l_longitude_180_to_180
        R.string.l_type_meters_0_to_9000 -> if (hebrew) R.string.he_l_type_meters_0_to_9000 else R.string.yi_l_type_meters_0_to_9000
        R.string.l_location_is_off_turn_it_on_or_choose_a_city -> if (hebrew) R.string.he_l_location_is_off_turn_it_on_or_choose_a_city else R.string.yi_l_location_is_off_turn_it_on_or_choose_a_city
        R.string.l_finding_your_location_up_to_2_minutes_best_outdoors -> if (hebrew) R.string.he_l_finding_your_location_up_to_2_minutes_best_outdoors else R.string.yi_l_finding_your_location_up_to_2_minutes_best_outdoors
        R.string.l_gps_did_not_work_choose_a_city_or_type_coordinates -> if (hebrew) R.string.he_l_gps_did_not_work_choose_a_city_or_type_coordinates else R.string.yi_l_gps_did_not_work_choose_a_city_or_type_coordinates
        R.string.l_no_gps_fix_choose_a_city_or_type_coordinates -> if (hebrew) R.string.he_l_no_gps_fix_choose_a_city_or_type_coordinates else R.string.yi_l_no_gps_fix_choose_a_city_or_type_coordinates
        R.string.l_no_location_permission_choose_a_city_or_type_coordinates -> if (hebrew) R.string.he_l_no_location_permission_choose_a_city_or_type_coordinates else R.string.yi_l_no_location_permission_choose_a_city_or_type_coordinates
        R.string.l_language -> if (hebrew) R.string.he_l_language else R.string.yi_l_language
        R.string.l_language_english -> if (hebrew) R.string.he_l_language_english else R.string.yi_l_language_english
        R.string.l_no_calendar_permission_events_can_still_be_saved_on_this_phone -> if (hebrew) R.string.he_l_no_calendar_permission_events_can_still_be_saved_on_this_phone else R.string.yi_l_no_calendar_permission_events_can_still_be_saved_on_this_phone
        R.string.l_end_of_calendar -> if (hebrew) R.string.he_l_end_of_calendar else R.string.yi_l_end_of_calendar
        R.string.l_not_a_date -> if (hebrew) R.string.he_l_not_a_date else R.string.yi_l_not_a_date
        R.string.l_type_month_day_year_mmddyyyy -> if (hebrew) R.string.he_l_type_month_day_year_mmddyyyy else R.string.yi_l_type_month_day_year_mmddyyyy
        R.string.l_key_test -> if (hebrew) R.string.he_l_key_test else R.string.yi_l_key_test
        R.string.l_press_any_key_to_see_its_code_back_or_the_same_key_3_times_leaves -> if (hebrew) R.string.he_l_press_any_key_to_see_its_code_back_or_the_same_key_3_times_leaves else R.string.yi_l_press_any_key_to_see_its_code_back_or_the_same_key_3_times_leaves
        R.string.l_at_start_time -> if (hebrew) R.string.he_l_at_start_time else R.string.yi_l_at_start_time
        R.string.l_1_hour_before -> if (hebrew) R.string.he_l_1_hour_before else R.string.yi_l_1_hour_before
        R.string.l_1_day_before -> if (hebrew) R.string.he_l_1_day_before else R.string.yi_l_1_day_before
        R.string.l_1_d_minutes_before -> if (hebrew) R.string.he_l_1_d_minutes_before else R.string.yi_l_1_d_minutes_before
        R.string.l_1_d_hours_before -> if (hebrew) R.string.he_l_1_d_hours_before else R.string.yi_l_1_d_hours_before
        R.string.l_type_a_title_first -> if (hebrew) R.string.he_l_type_a_title_first else R.string.yi_l_type_a_title_first
        R.string.l_could_not_save -> if (hebrew) R.string.he_l_could_not_save else R.string.yi_l_could_not_save
        R.string.l_not_saved -> if (hebrew) R.string.he_l_not_saved else R.string.yi_l_not_saved
        R.string.l_saved_on_this_phone_only -> if (hebrew) R.string.he_l_saved_on_this_phone_only else R.string.yi_l_saved_on_this_phone_only
        R.string.l_in_the_phone_calendar -> if (hebrew) R.string.he_l_in_the_phone_calendar else R.string.yi_l_in_the_phone_calendar
        R.string.l_deleted -> if (hebrew) R.string.he_l_deleted else R.string.yi_l_deleted
        R.string.l_allow_phone_calendar_access_to_delete_this_event -> if (hebrew) R.string.he_l_allow_phone_calendar_access_to_delete_this_event else R.string.yi_l_allow_phone_calendar_access_to_delete_this_event
        R.string.l_this_event_cannot_be_deleted_from_a_read_only_calendar -> if (hebrew) R.string.he_l_this_event_cannot_be_deleted_from_a_read_only_calendar else R.string.yi_l_this_event_cannot_be_deleted_from_a_read_only_calendar
        R.string.l_event_changed_or_is_no_longer_available -> if (hebrew) R.string.he_l_event_changed_or_is_no_longer_available else R.string.yi_l_event_changed_or_is_no_longer_available
        R.string.l_could_not_delete -> if (hebrew) R.string.he_l_could_not_delete else R.string.yi_l_could_not_delete
        R.string.l_this_removes_the_changed_occurrence_the_original_occurrence_may_reappear -> if (hebrew) R.string.he_l_this_removes_the_changed_occurrence_the_original_occurrence_may_reappear else R.string.yi_l_this_removes_the_changed_occurrence_the_original_occurrence_may_reappear
        R.string.l_this_deletes_the_whole_series -> if (hebrew) R.string.he_l_this_deletes_the_whole_series else R.string.yi_l_this_deletes_the_whole_series
        R.string.l_for_repeating_events_this_deletes_the_whole_series -> if (hebrew) R.string.he_l_for_repeating_events_this_deletes_the_whole_series else R.string.yi_l_for_repeating_events_this_deletes_the_whole_series
        R.string.l_offline_no_ads_no_internet -> if (hebrew) R.string.he_l_offline_no_ads_no_internet else R.string.yi_l_offline_no_ads_no_internet
        R.string.l_keys -> if (hebrew) R.string.he_l_keys else R.string.yi_l_keys
        R.string.l_next_previous_month -> if (hebrew) R.string.he_l_next_previous_month else R.string.yi_l_next_previous_month
        R.string.l_next_previous_year -> if (hebrew) R.string.he_l_next_previous_year else R.string.yi_l_next_previous_year
        R.string.l_hebrew_gregorian -> if (hebrew) R.string.he_l_hebrew_gregorian else R.string.yi_l_hebrew_gregorian
        R.string.l_settings_top_row -> if (hebrew) R.string.he_l_settings_top_row else R.string.yi_l_settings_top_row
        R.string.l_credits -> if (hebrew) R.string.he_l_credits else R.string.yi_l_credits
        R.string.l_open_the_selected_day -> if (hebrew) R.string.he_l_open_the_selected_day else R.string.yi_l_open_the_selected_day
        R.string.l_move_to_another_day -> if (hebrew) R.string.he_l_move_to_another_day else R.string.yi_l_move_to_another_day
        R.string.l_left_soft_key_the_menu -> if (hebrew) R.string.he_l_left_soft_key_the_menu else R.string.yi_l_left_soft_key_the_menu
        R.string.l_right_soft_key_new_event -> if (hebrew) R.string.he_l_right_soft_key_new_event else R.string.yi_l_right_soft_key_new_event
        R.string.l_change_month -> if (hebrew) R.string.he_l_change_month else R.string.yi_l_change_month
        R.string.l_change_year -> if (hebrew) R.string.he_l_change_year else R.string.yi_l_change_year
        R.string.l_hebrew_gregorian_months -> if (hebrew) R.string.he_l_hebrew_gregorian_months else R.string.yi_l_hebrew_gregorian_months
        R.string.l_leave_the_screen -> if (hebrew) R.string.he_l_leave_the_screen else R.string.yi_l_leave_the_screen
        R.string.l_touch -> if (hebrew) R.string.he_l_touch else R.string.yi_l_touch
        R.string.l_tap_a_day_to_select_it_tap_again_to_open_swipe_up_or_down_to_change_155 -> if (hebrew) R.string.he_l_tap_a_day_to_select_it_tap_again_to_open_swipe_up_or_down_to_change_155 else R.string.yi_l_tap_a_day_to_select_it_tap_again_to_open_swipe_up_or_down_to_change_155
        R.string.l_press_ok_or_tap_on_a_row_to_choose_use_days_for_an_event_of_several_156 -> if (hebrew) R.string.he_l_press_ok_or_tap_on_a_row_to_choose_use_days_for_an_event_of_several_156 else R.string.yi_l_press_ok_or_tap_on_a_row_to_choose_use_days_for_an_event_of_several_156
        R.string.l_settings_top_row_in_settings_press_0_for_english -> if (hebrew) R.string.he_l_settings_top_row_in_settings_press_0_for_english else R.string.yi_l_settings_top_row_in_settings_press_0_for_english
        R.string.l_open_a_day_then_ok_on_zmanim_left_right_another_day_0_today_ok_on_a_158 -> if (hebrew) R.string.he_l_open_a_day_then_ok_on_zmanim_left_right_another_day_0_today_ok_on_a_158 else R.string.yi_l_open_a_day_then_ok_on_zmanim_left_right_another_day_0_today_ok_on_a_158
        R.string.l_sunrise -> if (hebrew) R.string.he_l_sunrise else R.string.yi_l_sunrise
        R.string.l_sunset -> if (hebrew) R.string.he_l_sunset else R.string.yi_l_sunset
        R.string.l_candles -> if (hebrew) R.string.he_l_candles else R.string.yi_l_candles
        R.string.l_ends -> if (hebrew) R.string.he_l_ends else R.string.yi_l_ends
        R.string.l_day_1_d_of_2_d -> if (hebrew) R.string.he_l_day_1_d_of_2_d else R.string.yi_l_day_1_d_of_2_d
        R.string.l_1_d_day -> if (hebrew) R.string.he_l_1_d_day else R.string.yi_l_1_d_day
        R.string.l_1_d_days -> if (hebrew) R.string.he_l_1_d_days else R.string.yi_l_1_d_days
        R.string.l_1_s_to_2_s -> if (hebrew) R.string.he_l_1_s_to_2_s else R.string.yi_l_1_s_to_2_s
        R.string.l_daf_yomi -> if (hebrew) R.string.he_l_daf_yomi else R.string.yi_l_daf_yomi
        R.string.l_amud_yomi_dirshu -> if (hebrew) R.string.he_l_amud_yomi_dirshu else R.string.yi_l_amud_yomi_dirshu
        R.string.l_show_daf_yomi -> if (hebrew) R.string.he_l_show_daf_yomi else R.string.yi_l_show_daf_yomi
        R.string.l_show_amud_yomi -> if (hebrew) R.string.he_l_show_amud_yomi else R.string.yi_l_show_amud_yomi
        R.string.l_omer -> if (hebrew) R.string.he_l_omer else R.string.yi_l_omer
        R.string.l_dawn -> if (hebrew) R.string.he_l_dawn else R.string.yi_l_dawn
        R.string.l_morning -> if (hebrew) R.string.he_l_morning else R.string.yi_l_morning
        R.string.l_afternoon -> if (hebrew) R.string.he_l_afternoon else R.string.yi_l_afternoon
        R.string.l_evening -> if (hebrew) R.string.he_l_evening else R.string.yi_l_evening
        R.string.l_shabbos_yom_tov -> if (hebrew) R.string.he_l_shabbos_yom_tov else R.string.yi_l_shabbos_yom_tov
        R.string.l_usa_canada -> if (hebrew) R.string.he_l_usa_canada else R.string.yi_l_usa_canada
        R.string.l_israel -> if (hebrew) R.string.he_l_israel else R.string.yi_l_israel
        R.string.l_europe -> if (hebrew) R.string.he_l_europe else R.string.yi_l_europe
        R.string.l_candle_lighting_after_nightfall -> if (hebrew) R.string.he_l_candle_lighting_after_nightfall else R.string.yi_l_candle_lighting_after_nightfall
        R.string.l_shabbos_ends -> if (hebrew) R.string.he_l_shabbos_ends else R.string.yi_l_shabbos_ends
        R.string.l_yom_tov_ends -> if (hebrew) R.string.he_l_yom_tov_ends else R.string.yi_l_yom_tov_ends
        R.string.zm_alos198 -> if (hebrew) R.string.he_zm_alos198 else R.string.yi_zm_alos198
        R.string.zm_note_alos198 -> if (hebrew) R.string.he_zm_note_alos198 else R.string.yi_zm_note_alos198
        R.string.zm_alos161 -> if (hebrew) R.string.he_zm_alos161 else R.string.yi_zm_alos161
        R.string.zm_note_alos161 -> if (hebrew) R.string.he_zm_note_alos161 else R.string.yi_zm_note_alos161
        R.string.zm_alos72 -> if (hebrew) R.string.he_zm_alos72 else R.string.yi_zm_alos72
        R.string.zm_note_alos72 -> if (hebrew) R.string.he_zm_note_alos72 else R.string.yi_zm_note_alos72
        R.string.zm_mishey115 -> if (hebrew) R.string.he_zm_mishey115 else R.string.yi_zm_mishey115
        R.string.zm_note_mishey115 -> if (hebrew) R.string.he_zm_note_mishey115 else R.string.yi_zm_note_mishey115
        R.string.zm_mishey102 -> if (hebrew) R.string.he_zm_mishey102 else R.string.yi_zm_mishey102
        R.string.zm_note_mishey102 -> if (hebrew) R.string.he_zm_note_mishey102 else R.string.yi_zm_note_mishey102
        R.string.zm_civildawn -> if (hebrew) R.string.he_zm_civildawn else R.string.yi_zm_civildawn
        R.string.zm_note_civildawn -> if (hebrew) R.string.he_zm_note_civildawn else R.string.yi_zm_note_civildawn
        R.string.zm_sunrise -> if (hebrew) R.string.he_zm_sunrise else R.string.yi_zm_sunrise
        R.string.zm_note_sunrise -> if (hebrew) R.string.he_zm_note_sunrise else R.string.yi_zm_note_sunrise
        R.string.zm_shmamga198 -> if (hebrew) R.string.he_zm_shmamga198 else R.string.yi_zm_shmamga198
        R.string.zm_note_shmamga198 -> if (hebrew) R.string.he_zm_note_shmamga198 else R.string.yi_zm_note_shmamga198
        R.string.zm_shmamga161 -> if (hebrew) R.string.he_zm_shmamga161 else R.string.yi_zm_shmamga161
        R.string.zm_note_shmamga161 -> if (hebrew) R.string.he_zm_note_shmamga161 else R.string.yi_zm_note_shmamga161
        R.string.zm_shmamga72 -> if (hebrew) R.string.he_zm_shmamga72 else R.string.yi_zm_shmamga72
        R.string.zm_note_shmamga72 -> if (hebrew) R.string.he_zm_note_shmamga72 else R.string.yi_zm_note_shmamga72
        R.string.zm_shmagra -> if (hebrew) R.string.he_zm_shmagra else R.string.yi_zm_shmagra
        R.string.zm_note_shmagra -> if (hebrew) R.string.he_zm_note_shmagra else R.string.yi_zm_note_shmagra
        R.string.zm_tfilamga198 -> if (hebrew) R.string.he_zm_tfilamga198 else R.string.yi_zm_tfilamga198
        R.string.zm_note_tfilamga198 -> if (hebrew) R.string.he_zm_note_tfilamga198 else R.string.yi_zm_note_tfilamga198
        R.string.zm_tfilamga161 -> if (hebrew) R.string.he_zm_tfilamga161 else R.string.yi_zm_tfilamga161
        R.string.zm_note_tfilamga161 -> if (hebrew) R.string.he_zm_note_tfilamga161 else R.string.yi_zm_note_tfilamga161
        R.string.zm_tfilamga72 -> if (hebrew) R.string.he_zm_tfilamga72 else R.string.yi_zm_tfilamga72
        R.string.zm_note_tfilamga72 -> if (hebrew) R.string.he_zm_note_tfilamga72 else R.string.yi_zm_note_tfilamga72
        R.string.zm_tfilagra -> if (hebrew) R.string.he_zm_tfilagra else R.string.yi_zm_tfilagra
        R.string.zm_note_tfilagra -> if (hebrew) R.string.he_zm_note_tfilagra else R.string.yi_zm_note_tfilagra
        R.string.zm_chatzos -> if (hebrew) R.string.he_zm_chatzos else R.string.yi_zm_chatzos
        R.string.zm_note_chatzos -> if (hebrew) R.string.he_zm_note_chatzos else R.string.yi_zm_note_chatzos
        R.string.zm_minchagedgra -> if (hebrew) R.string.he_zm_minchagedgra else R.string.yi_zm_minchagedgra
        R.string.zm_note_minchagedgra -> if (hebrew) R.string.he_zm_note_minchagedgra else R.string.yi_zm_note_minchagedgra
        R.string.zm_minchaged72 -> if (hebrew) R.string.he_zm_minchaged72 else R.string.yi_zm_minchaged72
        R.string.zm_note_minchaged72 -> if (hebrew) R.string.he_zm_note_minchaged72 else R.string.yi_zm_note_minchaged72
        R.string.zm_minchaketgra -> if (hebrew) R.string.he_zm_minchaketgra else R.string.yi_zm_minchaketgra
        R.string.zm_note_minchaketgra -> if (hebrew) R.string.he_zm_note_minchaketgra else R.string.yi_zm_note_minchaketgra
        R.string.zm_minchaket72 -> if (hebrew) R.string.he_zm_minchaket72 else R.string.yi_zm_minchaket72
        R.string.zm_note_minchaket72 -> if (hebrew) R.string.he_zm_note_minchaket72 else R.string.yi_zm_note_minchaket72
        R.string.zm_plaggra -> if (hebrew) R.string.he_zm_plaggra else R.string.yi_zm_plaggra
        R.string.zm_note_plaggra -> if (hebrew) R.string.he_zm_note_plaggra else R.string.yi_zm_note_plaggra
        R.string.zm_plag72 -> if (hebrew) R.string.he_zm_plag72 else R.string.yi_zm_plag72
        R.string.zm_note_plag72 -> if (hebrew) R.string.he_zm_note_plag72 else R.string.yi_zm_note_plag72
        R.string.zm_sunset -> if (hebrew) R.string.he_zm_sunset else R.string.yi_zm_sunset
        R.string.zm_note_sunset -> if (hebrew) R.string.he_zm_note_sunset else R.string.yi_zm_note_sunset
        R.string.zm_bhsrt1324 -> if (hebrew) R.string.he_zm_bhsrt1324 else R.string.yi_zm_bhsrt1324
        R.string.zm_note_bhsrt1324 -> if (hebrew) R.string.he_zm_note_bhsrt1324 else R.string.yi_zm_note_bhsrt1324
        R.string.zm_bhsrt585 -> if (hebrew) R.string.he_zm_bhsrt585 else R.string.yi_zm_bhsrt585
        R.string.zm_note_bhsrt585 -> if (hebrew) R.string.he_zm_note_bhsrt585 else R.string.yi_zm_note_bhsrt585
        R.string.zm_civildusk -> if (hebrew) R.string.he_zm_civildusk else R.string.yi_zm_civildusk
        R.string.zm_note_civildusk -> if (hebrew) R.string.he_zm_note_civildusk else R.string.yi_zm_note_civildusk
        R.string.zm_tzeis7083 -> if (hebrew) R.string.he_zm_tzeis7083 else R.string.yi_zm_tzeis7083
        R.string.zm_note_tzeis7083 -> if (hebrew) R.string.he_zm_note_tzeis7083 else R.string.yi_zm_note_tzeis7083
        R.string.zm_tzeis85 -> if (hebrew) R.string.he_zm_tzeis85 else R.string.yi_zm_tzeis85
        R.string.zm_note_tzeis85 -> if (hebrew) R.string.he_zm_note_tzeis85 else R.string.yi_zm_note_tzeis85
        R.string.zm_tzeis42 -> if (hebrew) R.string.he_zm_tzeis42 else R.string.yi_zm_tzeis42
        R.string.zm_note_tzeis42 -> if (hebrew) R.string.he_zm_note_tzeis42 else R.string.yi_zm_note_tzeis42
        R.string.zm_tzeis50 -> if (hebrew) R.string.he_zm_tzeis50 else R.string.yi_zm_tzeis50
        R.string.zm_note_tzeis50 -> if (hebrew) R.string.he_zm_note_tzeis50 else R.string.yi_zm_note_tzeis50
        R.string.zm_tzeis72 -> if (hebrew) R.string.he_zm_tzeis72 else R.string.yi_zm_tzeis72
        R.string.zm_note_tzeis72 -> if (hebrew) R.string.he_zm_note_tzeis72 else R.string.yi_zm_note_tzeis72
        R.string.zm_chatzoslayla -> if (hebrew) R.string.he_zm_chatzoslayla else R.string.yi_zm_chatzoslayla
        R.string.zm_note_chatzoslayla -> if (hebrew) R.string.he_zm_note_chatzoslayla else R.string.yi_zm_note_chatzoslayla
        R.string.zm_candles -> if (hebrew) R.string.he_zm_candles else R.string.yi_zm_candles
        R.string.zm_note_candles -> if (hebrew) R.string.he_zm_note_candles else R.string.yi_zm_note_candles
        R.string.zm_havdalah -> if (hebrew) R.string.he_zm_havdalah else R.string.yi_zm_havdalah
        R.string.zm_note_havdalah -> if (hebrew) R.string.he_zm_note_havdalah else R.string.yi_zm_note_havdalah
        R.string.zm_fastbegins -> if (hebrew) R.string.he_zm_fastbegins else R.string.yi_zm_fastbegins
        R.string.zm_note_fastbegins -> if (hebrew) R.string.he_zm_note_fastbegins else R.string.yi_zm_note_fastbegins
        R.string.zm_fastends -> if (hebrew) R.string.he_zm_fastends else R.string.yi_zm_fastends
        R.string.zm_note_fastends -> if (hebrew) R.string.he_zm_note_fastends else R.string.yi_zm_note_fastends
        R.string.zm_chametzeatmga -> if (hebrew) R.string.he_zm_chametzeatmga else R.string.yi_zm_chametzeatmga
        R.string.zm_note_chametzeatmga -> if (hebrew) R.string.he_zm_note_chametzeatmga else R.string.yi_zm_note_chametzeatmga
        R.string.zm_chametzeatgra -> if (hebrew) R.string.he_zm_chametzeatgra else R.string.yi_zm_chametzeatgra
        R.string.zm_note_chametzeatgra -> if (hebrew) R.string.he_zm_note_chametzeatgra else R.string.yi_zm_note_chametzeatgra
        R.string.zm_chametzburnmga -> if (hebrew) R.string.he_zm_chametzburnmga else R.string.yi_zm_chametzburnmga
        R.string.zm_note_chametzburnmga -> if (hebrew) R.string.he_zm_note_chametzburnmga else R.string.yi_zm_note_chametzburnmga
        R.string.zm_chametzburngra -> if (hebrew) R.string.he_zm_chametzburngra else R.string.yi_zm_chametzburngra
        R.string.zm_note_chametzburngra -> if (hebrew) R.string.he_zm_note_chametzburngra else R.string.yi_zm_note_chametzburngra
        R.string.l_no_title -> if (hebrew) R.string.he_l_no_title else R.string.yi_l_no_title
        else -> error("Missing app translation resource: $id")
    }
}
