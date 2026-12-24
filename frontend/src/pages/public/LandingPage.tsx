import { Link } from 'react-router-dom';
import {
  ArrowRight,
  BarChart3,
  BookOpen,
  CalendarClock,
  CheckCircle2,
  Clock,
  GraduationCap,
  Lock,
  MessageSquare,
  ShieldCheck,
  Sparkles,
  UserCheck,
  Users,
} from 'lucide-react';
import { motion } from 'motion/react';
import {
  cardHoverVariant,
  fadeUpVariant,
  floatCardVariant,
  staggerContainerVariant,
} from '../../animations/variants';
import { BackendStatusBadge } from '../../components/common/BackendStatusBadge';
import { AttendanceRing } from '../../components/ui/AttendanceRing';

const PORTALS = [
  {
    id: 'student',
    title: 'Student Portal',
    description: 'Track attendance, internal test marks, timetables, and correction requests.',
    icon: GraduationCap,
    accent: 'var(--accent-lavender)',
    iconColor: 'var(--brand-primary)',
    to: '/preview/student',
    items: [
      'View subject-wise attendance',
      'View published internal marks',
      'View class timetable',
      'Request attendance corrections',
    ],
  },
  {
    id: 'teacher',
    title: 'Teacher Portal',
    description: 'Manage assigned classes, submit attendance, and review correction requests.',
    icon: BookOpen,
    accent: 'var(--accent-mint)',
    iconColor: 'var(--status-success)',
    to: '/preview/teacher',
    items: [
      'Mark & confirm class attendance',
      'Update internal test marks',
      'View teaching timetable',
      'Approve corrections within 24h',
    ],
  },
  {
    id: 'admin',
    title: 'Admin Portal',
    description: 'Orchestrate bulk onboarding, timetables, departments, and audit logs.',
    icon: ShieldCheck,
    accent: 'var(--accent-sky)',
    iconColor: 'var(--status-info)',
    to: '/preview/admin',
    items: [
      'Manage student & faculty accounts',
      'Upload Excel/CSV timetables',
      'Configure departments & sections',
      'Monitor campus operations',
    ],
  },
];

const FEATURES = [
  {
    title: 'Smart Attendance',
    description:
      'Session-linked attendance with transactional submission, automatic percentage calculation, and zero duplicate records.',
    icon: UserCheck,
    span: 'md:col-span-2',
    badge: 'Core Workflow',
  },
  {
    title: 'Strict 24-Hour Policy',
    description:
      'Enforced at both backend Clock and PostgreSQL levels. After 24 hours, records lock permanently.',
    icon: Lock,
    span: 'md:col-span-1',
    badge: 'Immutable Rule',
  },
  {
    title: 'WhatsApp Parent Alerts',
    description:
      'Automated absence and correction notifications via Meta WhatsApp Cloud API with consent & outbox reliability.',
    icon: MessageSquare,
    span: 'md:col-span-1',
    badge: 'Phase 10',
  },
  {
    title: 'Academic Performance',
    description:
      'Subject-wise internal test marks, interactive performance charts, and exportable academic reports.',
    icon: BarChart3,
    span: 'md:col-span-2',
    badge: 'Analytics',
  },
  {
    title: 'Digital Timetable',
    description:
      'Excel/CSV timetable uploads with automatic conflict detection across lecturers, classrooms, and sections.',
    icon: CalendarClock,
    span: 'md:col-span-1',
    badge: 'Conflict-Free',
  },
  {
    title: 'Secure Student Records',
    description:
      'USN-based identity, BCrypt hashing, role & object-level authorization, and append-only audit logs.',
    icon: Users,
    span: 'md:col-span-2',
    badge: 'Security First',
  },
];

export function LandingPage() {
  return (
    <div className="relative overflow-hidden">
      {/* Subtle pastel ambient background accents */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-24 left-1/2 -translate-x-1/2 h-96 w-[46rem] rounded-full opacity-35 blur-3xl"
        style={{
          background:
            'radial-gradient(circle, var(--brand-primary) 0%, var(--brand-secondary) 45%, transparent 75%)',
        }}
      />

      {/* Hero Section */}
      <section className="relative mx-auto max-w-7xl px-4 pt-12 pb-16 sm:px-6 lg:px-8 lg:pt-20">
        <div className="grid grid-cols-1 items-center gap-12 lg:grid-cols-12">
          <motion.div
            variants={staggerContainerVariant}
            initial="hidden"
            animate="visible"
            className="lg:col-span-7 space-y-6"
          >
            <motion.div variants={fadeUpVariant}>
              <span
                className="inline-flex items-center gap-2 rounded-full px-3.5 py-1.5 text-xs font-semibold border"
                style={{
                  backgroundColor: 'var(--brand-soft)',
                  color: 'var(--brand-primary)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                Phase 1 Foundation &bull; UI Preview Mode
              </span>
            </motion.div>

            <motion.h1
              variants={fadeUpVariant}
              className="text-4xl font-extrabold tracking-tight sm:text-5xl lg:text-6xl leading-[1.08]"
              style={{ color: 'var(--text-primary)' }}
            >
              Your Campus.{' '}
              <span
                className="bg-clip-text text-transparent"
                style={{
                  backgroundImage:
                    'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))',
                }}
              >
                Connected.
              </span>
            </motion.h1>

            <motion.p
              variants={fadeUpVariant}
              className="max-w-xl text-base sm:text-lg leading-relaxed"
              style={{ color: 'var(--text-secondary)' }}
            >
              One intelligent platform for attendance, academics, timetables and campus
              management. Designed for 2,000+ students, lecturers, and administrators.
            </motion.p>

            <motion.div
              variants={fadeUpVariant}
              className="flex flex-wrap items-center gap-3 pt-2"
            >
              <Link
                to="/preview/student"
                className="inline-flex items-center gap-2 rounded-full px-6 py-3 text-sm font-semibold text-white shadow-md transition-transform hover:scale-[1.02] active:scale-[0.98]"
                style={{
                  background:
                    'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))',
                }}
              >
                Get Started
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>

              <a
                href="#features"
                className="inline-flex items-center gap-2 rounded-full px-6 py-3 text-sm font-semibold border transition-colors"
                style={{
                  backgroundColor: 'var(--bg-card)',
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--text-primary)',
                }}
              >
                Explore Features
              </a>
            </motion.div>

            {/* Local Dev Backend Connectivity Status */}
            <motion.div variants={fadeUpVariant} className="pt-4 max-w-xl">
              <p
                className="mb-2 text-[11px] font-semibold uppercase tracking-wider"
                style={{ color: 'var(--text-secondary)' }}
              >
                Local Development Backend Status
              </p>
              <BackendStatusBadge />
            </motion.div>
          </motion.div>

          {/* Animated Bento Dashboard Preview */}
          <div className="lg:col-span-5 relative">
            <motion.div
              variants={fadeUpVariant}
              initial="hidden"
              animate="visible"
              className="bento-card p-6 space-y-5"
            >
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                    Fictional Academic Preview
                  </p>
                  <h2 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
                    Semester Overview
                  </h2>
                </div>
                <span
                  className="rounded-full px-2.5 py-1 text-xs font-semibold"
                  style={{
                    backgroundColor: 'var(--status-success-soft)',
                    color: 'var(--status-success)',
                  }}
                >
                  On Track
                </span>
              </div>

              <div className="grid grid-cols-2 gap-4">
                <motion.div
                  variants={floatCardVariant}
                  initial="initial"
                  animate="animate"
                  className="rounded-2xl p-4 border flex flex-col items-center justify-center"
                  style={{
                    backgroundColor: 'var(--bg-elevated)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <AttendanceRing percentage={88} label="Overall Attendance" />
                </motion.div>

                <div
                  className="rounded-2xl p-4 border flex flex-col justify-between"
                  style={{
                    backgroundColor: 'var(--bg-elevated)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <span className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                    Internal Avg
                  </span>
                  <div
                    className="text-3xl font-bold tabular-nums"
                    style={{ color: 'var(--brand-primary)' }}
                  >
                    84.5%
                  </div>
                  <span className="text-xs" style={{ color: 'var(--status-success)' }}>
                    +4.2% vs last test
                  </span>
                </div>
              </div>

              <div
                className="rounded-2xl p-3.5 border flex items-center justify-between gap-3"
                style={{
                  backgroundColor: 'var(--status-warning-soft)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <div className="flex items-center gap-2.5">
                  <Clock
                    className="h-4 w-4 shrink-0"
                    style={{ color: 'var(--status-warning)' }}
                    aria-hidden="true"
                  />
                  <div className="text-xs">
                    <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      24h Correction Window
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Sample: 18h 20m remaining before lock
                    </p>
                  </div>
                </div>
                <span
                  className="text-xs font-bold tabular-nums"
                  style={{ color: 'var(--status-warning)' }}
                >
                  ACTIVE
                </span>
              </div>
            </motion.div>
          </div>
        </div>
      </section>

      {/* Portal Selection Bento Cards */}
      <section id="portals" className="mx-auto max-w-7xl px-4 py-14 sm:px-6 lg:px-8">
        <div className="mb-8 flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div>
            <h2
              className="text-2xl sm:text-3xl font-bold tracking-tight"
              style={{ color: 'var(--text-primary)' }}
            >
              Role-Based Portals
            </h2>
            <p className="mt-1 text-sm sm:text-base" style={{ color: 'var(--text-secondary)' }}>
              Explore the Phase 1 UI previews (fictional data only; authentication arrives in Phase 4).
            </p>
          </div>
        </div>

        <motion.div
          variants={staggerContainerVariant}
          initial="hidden"
          whileInView="visible"
          viewport={{ once: true, amount: 0.15 }}
          className="grid grid-cols-1 gap-6 md:grid-cols-3"
        >
          {PORTALS.map((portal) => {
            const Icon = portal.icon;
            return (
              <motion.div
                key={portal.id}
                variants={fadeUpVariant}
                whileHover="hover"
                initial="rest"
                animate="rest"
                className="bento-card p-6 flex flex-col justify-between"
              >
                <motion.div variants={cardHoverVariant} className="space-y-4">
                  <div
                    className="inline-flex h-12 w-12 items-center justify-center rounded-2xl"
                    style={{ backgroundColor: portal.accent, color: portal.iconColor }}
                  >
                    <Icon className="h-6 w-6" aria-hidden="true" />
                  </div>

                  <div>
                    <h3 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
                      {portal.title}
                    </h3>
                    <p className="mt-1 text-sm" style={{ color: 'var(--text-secondary)' }}>
                      {portal.description}
                    </p>
                  </div>

                  <ul className="space-y-2 pt-1">
                    {portal.items.map((item) => (
                      <li
                        key={item}
                        className="flex items-center gap-2 text-sm"
                        style={{ color: 'var(--text-primary)' }}
                      >
                        <CheckCircle2
                          className="h-4 w-4 shrink-0"
                          style={{ color: portal.iconColor }}
                          aria-hidden="true"
                        />
                        <span>{item}</span>
                      </li>
                    ))}
                  </ul>
                </motion.div>

                <Link
                  to={portal.to}
                  className="mt-6 inline-flex items-center justify-between rounded-xl px-4 py-2.5 text-sm font-semibold border transition-colors"
                  style={{
                    backgroundColor: 'var(--bg-elevated)',
                    borderColor: 'var(--border-subtle)',
                    color: 'var(--text-primary)',
                  }}
                >
                  <span>Open UI Preview</span>
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </motion.div>
            );
          })}
        </motion.div>
      </section>

      {/* Features Bento Grid */}
      <section id="features" className="mx-auto max-w-7xl px-4 py-14 sm:px-6 lg:px-8">
        <div className="mb-8">
          <h2
            className="text-2xl sm:text-3xl font-bold tracking-tight"
            style={{ color: 'var(--text-primary)' }}
          >
            Engineered for Institutional Scale
          </h2>
          <p className="mt-1 text-sm sm:text-base" style={{ color: 'var(--text-secondary)' }}>
            Modular monolith architecture built with Java 21, Spring Boot, PostgreSQL, and React.
          </p>
        </div>

        <motion.div
          variants={staggerContainerVariant}
          initial="hidden"
          whileInView="visible"
          viewport={{ once: true, amount: 0.1 }}
          className="grid grid-cols-1 gap-5 md:grid-cols-3"
        >
          {FEATURES.map((feature) => {
            const Icon = feature.icon;
            return (
              <motion.div
                key={feature.title}
                variants={fadeUpVariant}
                className={`bento-card p-6 ${feature.span} flex flex-col justify-between gap-4`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div
                    className="inline-flex h-11 w-11 items-center justify-center rounded-2xl"
                    style={{
                      backgroundColor: 'var(--brand-soft)',
                      color: 'var(--brand-primary)',
                    }}
                  >
                    <Icon className="h-5 w-5" aria-hidden="true" />
                  </div>
                  <span
                    className="rounded-full px-2.5 py-0.5 text-[11px] font-semibold"
                    style={{
                      backgroundColor: 'var(--bg-elevated)',
                      color: 'var(--text-secondary)',
                    }}
                  >
                    {feature.badge}
                  </span>
                </div>

                <div>
                  <h3 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
                    {feature.title}
                  </h3>
                  <p className="mt-1.5 text-sm leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
                    {feature.description}
                  </p>
                </div>
              </motion.div>
            );
          })}
        </motion.div>
      </section>
    </div>
  );
}
