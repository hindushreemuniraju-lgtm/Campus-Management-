import {
  Award,
  Bell,
  BookOpen,
  Building2,
  CalendarDays,
  ClipboardCheck,
  ClipboardList,
  Clock,
  DoorOpen,
  FileSpreadsheet,
  GraduationCap,
  LayoutDashboard,
  ShieldCheck,
  UserCircle,
  Users,
} from 'lucide-react';
import type { NavItem } from './AuthenticatedShell';

export const ADMIN_NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', to: '/admin/dashboard', icon: LayoutDashboard },
  { label: 'Academic Structure', to: '/admin/academics', icon: Building2 },
  { label: 'Student Directory', to: '/admin/students', icon: GraduationCap },
  { label: 'Teacher Directory', to: '/admin/teachers', icon: Users },
  { label: 'Faculty Assignments', to: '/admin/assignments', icon: ClipboardList },
  { label: 'Timetables', to: '/admin/timetable', icon: CalendarDays },
  { label: 'Classrooms', to: '/admin/classrooms', icon: DoorOpen },
  { label: 'Periods & Breaks', to: '/admin/periods', icon: Clock },
  { label: 'Attendance Reports', to: '/admin/attendance', icon: ClipboardCheck },
  { label: 'Correction Audit', to: '/admin/attendance/corrections', icon: ShieldCheck },
  { label: 'Assessment Policies', to: '/admin/assessment-policies', icon: ShieldCheck },
  { label: 'Marks & Reports', to: '/admin/marks', icon: Award },
  { label: 'Notifications & Outbox', to: '/admin/notifications', icon: Bell },
  { label: 'Bulk Import', to: '/admin/import', icon: FileSpreadsheet },
  { label: 'Accounts & Audit', to: '/admin/accounts', icon: ShieldCheck },
];

export const TEACHER_NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', to: '/teacher/dashboard', icon: LayoutDashboard },
  { label: 'Timetable', to: '/teacher/timetable', icon: CalendarDays },
  { label: 'Attendance', to: '/teacher/attendance', icon: ClipboardCheck },
  { label: 'Correction Inbox', to: '/teacher/attendance/corrections', icon: ClipboardList },
  { label: 'Internal Marks', to: '/teacher/marks', icon: Award },
  { label: 'Notifications', to: '/notifications', icon: Bell },
  { label: 'Assigned Subjects', to: '/teacher/assignments', icon: BookOpen },
  { label: 'My Students', to: '/teacher/students', icon: Users },
  { label: 'Profile', to: '/teacher/profile', icon: UserCircle },
];

export const STUDENT_NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', to: '/student/dashboard', icon: LayoutDashboard },
  { label: 'Timetable', to: '/student/timetable', icon: CalendarDays },
  { label: 'Attendance', to: '/student/attendance', icon: ClipboardCheck },
  { label: 'Corrections', to: '/student/attendance/corrections', icon: ClipboardList },
  { label: 'Internal Marks', to: '/student/marks', icon: Award },
  { label: 'Notifications', to: '/notifications', icon: Bell },
  { label: 'My Subjects', to: '/student/subjects', icon: BookOpen },
  { label: 'Profile', to: '/student/profile', icon: UserCircle },
];
