import {
  AreaChart,
  Area,
  PieChart,
  Pie,
  Cell,
  XAxis,
  YAxis,
  Tooltip,
  ResponsiveContainer,
  CartesianGrid,
} from "recharts"

const TOOLTIP_STYLE = {
  background: "var(--cv-surface)",
  border: "1px solid var(--cv-border)",
  borderRadius: 10,
  color: "var(--cv-text)",
  fontSize: 12,
}

export function ActivityAreaChart({ data }) {
  return (
    <ResponsiveContainer width="100%" height="100%" minWidth={0} minHeight={0}>
      <AreaChart data={data} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}>
        <defs>
          <linearGradient id="activityFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="5%" stopColor="#16A34A" stopOpacity={0.36} />
            <stop offset="95%" stopColor="#84CC16" stopOpacity={0.03} />
          </linearGradient>
        </defs>
        <CartesianGrid strokeDasharray="3 3" stroke="var(--cv-border)" vertical={false} />
        <XAxis dataKey="date" tick={{ fill: "var(--cv-muted)", fontSize: 12 }} tickLine={false} axisLine={false} interval="preserveStartEnd" />
        <YAxis allowDecimals={false} tick={{ fill: "var(--cv-muted)", fontSize: 12 }} tickLine={false} axisLine={false} width={36} />
        <Tooltip contentStyle={TOOLTIP_STYLE} labelStyle={{ color: "var(--cv-text)" }} />
        <Area
          type="monotone"
          dataKey="submissions"
          name="Submissions"
          stroke="#16A34A"
          strokeWidth={2.5}
          fill="url(#activityFill)"
          dot={{ r: 2.5, fill: "#84CC16", strokeWidth: 0 }}
          activeDot={{ r: 5, fill: "#16A34A", stroke: "#fff", strokeWidth: 1.5 }}
        />
      </AreaChart>
    </ResponsiveContainer>
  )
}

export function CoverageDonutChart({ data }) {
  return (
    <ResponsiveContainer width="100%" height="100%" minWidth={0} minHeight={0}>
      <PieChart>
        <Pie
          data={data}
          dataKey="value"
          nameKey="name"
          cx="50%"
          cy="50%"
          innerRadius={58}
          outerRadius={80}
          paddingAngle={3}
          startAngle={90}
          endAngle={-270}
          stroke="none"
        >
          {data.map((item) => <Cell key={item.name} fill={item.color} />)}
        </Pie>
        <Tooltip contentStyle={TOOLTIP_STYLE} />
      </PieChart>
    </ResponsiveContainer>
  )
}
