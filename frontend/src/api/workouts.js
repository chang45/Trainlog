import { http } from './http'

export const saveWorkout = data => http.post('/workouts/sessions', data).then(res => res.data)
export const fetchWorkouts = () => http.get('/workouts/sessions').then(res => res.data)
export const fetchWorkout = id => http.get('/workouts/sessions/' + id).then(res => res.data)
export const fetchPersonalRecords = () => http.get('/workouts/personal-records').then(res => res.data)
export const fetchExerciseTrend = params => http.get('/workouts/exercise-trend', { params }).then(res => res.data)
export const fetchCalendar = (from, to) => http.get('/workouts/calendar', { params: { from, to } }).then(res => res.data)
export const fetchWeeklySummary = () => http.get('/workouts/weekly-summary').then(res => res.data)
export const syncNotifications = () => http.post('/workouts/notifications/sync').then(res => res.data)
export const fetchUnreadNotifications = () => http.get('/workouts/notifications/unread').then(res => res.data)
export const markNotificationsRead = id => http.post('/workouts/notifications/read', null, { params: id == null ? {} : { id } }).then(res => res.data)
