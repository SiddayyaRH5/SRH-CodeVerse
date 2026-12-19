const BACK_CLUSTERS = [
  [150, 236, 58, "#14532d"],
  [204, 170, 56, "#166534"],
  [262, 120, 54, "#15803d"],
  [332, 92, 58, "#166534"],
  [406, 120, 56, "#14532d"],
  [468, 168, 56, "#166534"],
  [518, 228, 54, "#15803d"],
  [170, 292, 50, "#166534"],
  [468, 292, 52, "#14532d"],
  [250, 300, 44, "#15803d"],
  [396, 296, 44, "#166534"],
  [320, 170, 50, "#15803d"],
  [216, 236, 46, "#14532d"],
  [426, 232, 46, "#166534"],
]

const MID_CLUSTERS = [
  [132, 258, 40, "#16a34a"],
  [180, 210, 42, "#22c55e"],
  [232, 164, 40, "#16a34a"],
  [286, 128, 38, "#22c55e"],
  [340, 112, 40, "#16a34a"],
  [390, 140, 38, "#22c55e"],
  [444, 164, 40, "#16a34a"],
  [496, 206, 38, "#22c55e"],
  [524, 254, 36, "#16a34a"],
  [172, 300, 36, "#16a34a"],
  [236, 288, 34, "#22c55e"],
  [300, 268, 32, "#16a34a"],
  [378, 264, 34, "#22c55e"],
  [458, 300, 34, "#16a34a"],
  [300, 188, 36, "#22c55e"],
  [364, 186, 36, "#16a34a"],
  [196, 258, 32, "#22c55e"],
  [438, 248, 32, "#22c55e"],
]

const FRONT_CLUSTERS = [
  [148, 238, 20, "#84cc16"],
  [196, 148, 22, "#a3e635"],
  [254, 98, 20, "#84cc16"],
  [318, 72, 22, "#a3e635"],
  [388, 102, 20, "#84cc16"],
  [464, 148, 21, "#a3e635"],
  [518, 214, 19, "#84cc16"],
  [486, 262, 18, "#a3e635"],
  [178, 264, 19, "#a3e635"],
  [238, 204, 18, "#84cc16"],
  [306, 148, 20, "#a3e635"],
  [370, 136, 18, "#84cc16"],
  [430, 192, 19, "#a3e635"],
  [280, 238, 17, "#84cc16"],
  [352, 228, 17, "#a3e635"],
  [444, 242, 16, "#84cc16"],
]

const SPARK_CLUSTERS = [
  [118, 224, 7, "#bef264"],
  [214, 122, 6, "#dcfce7"],
  [292, 82, 6, "#bef264"],
  [356, 58, 5, "#dcfce7"],
  [430, 96, 6, "#bef264"],
  [506, 168, 5, "#dcfce7"],
  [542, 236, 6, "#bef264"],
  [222, 182, 5, "#dcfce7"],
  [326, 142, 6, "#bef264"],
  [412, 216, 5, "#dcfce7"],
  [278, 282, 5, "#bef264"],
  [470, 278, 5, "#dcfce7"],
  [136, 292, 5, "#bef264"],
  [372, 170, 5, "#dcfce7"],
]

const NODES = [
  [306, 320, 4.6],
  [278, 280, 4],
  [332, 304, 4.2],
  [228, 286, 4],
  [404, 288, 4.2],
  [302, 236, 4],
  [178, 240, 4.2],
  [468, 226, 4.2],
  [104, 184, 3.6],
  [544, 166, 3.6],
  [302, 98, 4.2],
  [238, 92, 3.6],
  [382, 96, 3.8],
  [372, 58, 3.4],
  [252, 54, 3.4],
  [158, 336, 3.8],
  [108, 318, 3.4],
  [486, 324, 3.8],
  [556, 290, 3.4],
  [198, 318, 3.4],
  [446, 314, 3.4],
  [96, 296, 3.2],
  [528, 314, 3.2],
]

const LEAVES = [
  [92, 128, -28, 0.9, "#86efac", -0.5, 8.5],
  [556, 104, 26, 0.8, "#a3e635", -2.1, 9.5],
  [596, 300, 64, 0.82, "#4ade80", -3.4, 8.8],
  [68, 356, -48, 0.86, "#a3e635", -1.2, 10],
  [148, 72, 12, 0.7, "#d9f99d", -4.2, 9.2],
  [486, 62, -16, 0.72, "#86efac", -2.8, 8.4],
  [406, 42, 28, 0.66, "#4ade80", -0.9, 9.8],
  [262, 34, -34, 0.64, "#a3e635", -3.8, 8.9],
  [610, 190, 76, 0.7, "#86efac", -5.1, 10.4],
  [58, 532, -62, 0.68, "#a3e635", -2.5, 9.6],
]

const PARTICLES = [
  [120, 420, 2.2, "#86efac", -0.4, 9, 10],
  [90, 250, 1.8, "#a3e635", -2.2, 11, -8],
  [186, 480, 2.4, "#d9f99d", -5.1, 10, 12],
  [520, 430, 2, "#4ade80", -1.3, 9.5, -10],
  [570, 250, 1.9, "#a3e635", -3.6, 12, 8],
  [470, 500, 2.2, "#86efac", -6.2, 10.5, -12],
  [340, 560, 1.8, "#d9f99d", -2.9, 9.8, 6],
  [220, 112, 1.8, "#86efac", -4.4, 11.2, -7],
  [430, 84, 2.2, "#a3e635", -0.8, 9.4, 9],
  [548, 150, 1.6, "#d9f99d", -5.7, 10.8, -6],
  [64, 470, 1.6, "#86efac", -3.1, 11.6, 7],
  [606, 396, 1.7, "#a3e635", -1.9, 10.2, -8],
  [250, 592, 1.6, "#86efac", -4.8, 12, 6],
  [410, 600, 1.8, "#d9f99d", -0.2, 10.6, -7],
  [158, 196, 1.5, "#a3e635", -6.6, 11, 8],
  [500, 322, 1.5, "#86efac", -2.4, 9.2, -6],
  [280, 60, 1.4, "#d9f99d", -1.4, 10.4, 5],
  [360, 602, 1.5, "#a3e635", -5.4, 11.4, -5],
]

function Cluster({ data, index }) {
  const [x, y, radius, fill] = data
  const rotation = ((index * 47) % 60) - 30
  return (
    <g transform={`rotate(${rotation} ${x} ${y})`}>
      <g className="kt-svg-cluster" style={{ "--kt-delay": `${(index % 9) * -0.7}s` }}>
        <ellipse cx={x - radius * 0.26} cy={y} rx={radius} ry={radius * 0.78} fill={fill} />
        <ellipse
          cx={x + radius * 0.3}
          cy={y + radius * 0.1}
          rx={radius * 0.8}
          ry={radius * 0.66}
          fill={fill}
          opacity="0.94"
        />
        <ellipse
          cx={x + radius * 0.04}
          cy={y - radius * 0.3}
          rx={radius * 0.72}
          ry={radius * 0.58}
          fill={fill}
          opacity="0.9"
        />
        <ellipse
          cx={x - radius * 0.32}
          cy={y - radius * 0.42}
          rx={radius * 0.34}
          ry={radius * 0.17}
          fill="#dcfce7"
          opacity="0.14"
        />
      </g>
    </g>
  )
}

/**
 * Original layered SVG knowledge-tree illustration. Used as the no-WebGL /
 * reduced-capability fallback so the hero keeps its identity everywhere.
 */
export default function KnowledgeTreeFallback() {
  return (
    <svg
      className="kt-fallback"
      viewBox="0 0 640 640"
      preserveAspectRatio="xMidYMid meet"
      role="presentation"
      focusable="false"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="ktf-trunk" x1="0%" y1="100%" x2="100%" y2="0%">
          <stop offset="0%" stopColor="#0b3320" />
          <stop offset="45%" stopColor="#166534" />
          <stop offset="78%" stopColor="#1f7a45" />
          <stop offset="100%" stopColor="#0f3d24" />
        </linearGradient>
        <linearGradient id="ktf-branch" x1="0%" y1="100%" x2="0%" y2="0%">
          <stop offset="0%" stopColor="#14532d" />
          <stop offset="55%" stopColor="#166534" />
          <stop offset="100%" stopColor="#16a34a" />
        </linearGradient>
        <linearGradient id="ktf-root" x1="0%" y1="0%" x2="0%" y2="100%">
          <stop offset="0%" stopColor="#0b2f1c" />
          <stop offset="100%" stopColor="#166534" />
        </linearGradient>
        <radialGradient id="ktf-platform" cx="50%" cy="42%" r="62%">
          <stop offset="0%" stopColor="#1d7a48" />
          <stop offset="52%" stopColor="#0f3d24" />
          <stop offset="100%" stopColor="#061a0f" />
        </radialGradient>
        <radialGradient id="ktf-platform-glow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stopColor="#bef264" stopOpacity="0.55" />
          <stop offset="42%" stopColor="#4ade80" stopOpacity="0.28" />
          <stop offset="100%" stopColor="#22c55e" stopOpacity="0" />
        </radialGradient>
        <linearGradient id="ktf-ring" x1="0%" y1="0%" x2="100%" y2="0%">
          <stop offset="0%" stopColor="#4ade80" stopOpacity="0" />
          <stop offset="28%" stopColor="#86efac" stopOpacity="0.85" />
          <stop offset="62%" stopColor="#a3e635" stopOpacity="0.9" />
          <stop offset="100%" stopColor="#4ade80" stopOpacity="0" />
        </linearGradient>
        <linearGradient id="ktf-flow" x1="0%" y1="100%" x2="0%" y2="0%">
          <stop offset="0%" stopColor="#f7fee7" />
          <stop offset="55%" stopColor="#a3e635" />
          <stop offset="100%" stopColor="#4ade80" stopOpacity="0.2" />
        </linearGradient>
        <radialGradient id="ktf-node" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stopColor="#ffffff" stopOpacity="0.95" />
          <stop offset="32%" stopColor="#d9f99d" stopOpacity="0.7" />
          <stop offset="100%" stopColor="#84cc16" stopOpacity="0" />
        </radialGradient>
        <filter id="ktf-soft" x="-60%" y="-60%" width="220%" height="220%">
          <feGaussianBlur stdDeviation="9" />
        </filter>
        <filter id="ktf-glow" x="-80%" y="-80%" width="260%" height="260%">
          <feGaussianBlur stdDeviation="3.4" result="blur" />
          <feMerge>
            <feMergeNode in="blur" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>
      </defs>

      {/* Rotating energy rings */}
      <g transform="rotate(-14 320 320)">
        <ellipse cx="320" cy="322" rx="284" ry="76" fill="none" stroke="url(#ktf-ring)" strokeWidth="1.6" opacity="0.72" />
        <ellipse
          className="kt-svg-ring-dash"
          cx="320"
          cy="322"
          rx="266"
          ry="68"
          fill="none"
          stroke="#a3e635"
          strokeWidth="2.2"
          strokeLinecap="round"
          strokeDasharray="26 160"
          opacity="0.7"
        />
      </g>
      <g transform="rotate(16 320 320)">
        <ellipse cx="320" cy="318" rx="242" ry="62" fill="none" stroke="url(#ktf-ring)" strokeWidth="1.3" opacity="0.55" />
        <ellipse
          className="kt-svg-ring-dash kt-svg-ring-dash--slow"
          cx="320"
          cy="318"
          rx="226"
          ry="55"
          fill="none"
          stroke="#4ade80"
          strokeWidth="2"
          strokeLinecap="round"
          strokeDasharray="14 140"
          opacity="0.6"
        />
      </g>

      {/* Glowing platform beneath the roots */}
      <g className="kt-svg-platform">
        <ellipse cx="320" cy="556" rx="268" ry="68" fill="url(#ktf-platform-glow)" opacity="0.9" />
        <ellipse
          className="kt-svg-platform-pulse"
          cx="320"
          cy="542"
          rx="236"
          ry="54"
          fill="url(#ktf-platform)"
          stroke="#4ade80"
          strokeOpacity="0.55"
          strokeWidth="1.4"
        />
        <ellipse cx="320" cy="541" rx="228" ry="50" fill="none" stroke="#86efac" strokeOpacity="0.35" strokeWidth="1.2" />
        <ellipse
          className="kt-svg-platform-ring"
          cx="320"
          cy="544"
          rx="188"
          ry="40"
          fill="none"
          stroke="#a3e635"
          strokeOpacity="0.35"
          strokeWidth="1.4"
          strokeDasharray="10 16"
        />
        <ellipse cx="320" cy="539" rx="132" ry="27" fill="rgba(5, 32, 18, 0.45)" filter="url(#ktf-soft)" />
      </g>

      {/* Tree */}
      <g className="kt-svg-tree">
        {/* Roots */}
        <g fill="url(#ktf-root)" stroke="#0a2a18" strokeOpacity="0.45" strokeWidth="0.8">
          <path d="M318 520 C 286 520 246 530 196 544 C 244 538 286 531 318 532 Z" />
          <path d="M322 520 C 354 520 394 530 446 544 C 398 538 356 531 322 532 Z" />
          <path d="M314 524 C 278 530 230 540 170 548 C 228 547 280 541 316 535 Z" />
          <path d="M326 524 C 362 530 410 540 470 548 C 412 547 360 541 324 535 Z" />
          <path d="M316 526 C 300 536 282 546 262 554 C 286 548 306 540 322 532 Z" />
          <path d="M324 526 C 340 536 358 546 378 554 C 354 548 334 540 318 532 Z" />
        </g>
        <g fill="none" stroke="#4ade80" strokeOpacity="0.32" strokeWidth="1.8" strokeLinecap="round">
          <path d="M318 526 C 280 530 230 540 178 546" />
          <path d="M322 526 C 360 530 410 540 462 546" />
        </g>

        {/* Trunk */}
        <path
          d="M284 520 C 294 478 298 436 294 392 C 290 350 272 316 276 272 C 278 234 292 202 306 170 C 311 206 307 240 315 270 C 324 306 343 338 347 384 C 351 430 347 478 360 520 C 342 532 300 532 284 520 Z"
          fill="url(#ktf-trunk)"
        />
        <path
          d="M296 512 C 304 462 306 414 300 370 C 294 322 286 292 288 252"
          fill="none"
          stroke="#86efac"
          strokeOpacity="0.24"
          strokeWidth="7"
          strokeLinecap="round"
        />
        <path
          d="M340 510 C 344 460 340 416 334 372"
          fill="none"
          stroke="#04180d"
          strokeOpacity="0.35"
          strokeWidth="8"
          strokeLinecap="round"
        />
        <g fill="none" stroke="#062112" strokeOpacity="0.38" strokeWidth="1.8" strokeLinecap="round">
          <path d="M304 492 C 310 470 314 452 316 428" />
          <path d="M330 486 C 326 462 320 446 316 420" />
          <path d="M300 356 C 306 332 314 312 320 288" />
          <path d="M332 350 C 326 330 316 312 308 290" />
          <path d="M296 250 C 300 232 304 214 304 198" />
        </g>

        {/* Branches */}
        <g fill="none" stroke="url(#ktf-branch)" strokeLinecap="round" strokeLinejoin="round">
          <path d="M310 322 C 264 294 218 282 178 240" strokeWidth="15" />
          <path d="M228 286 C 202 250 188 222 172 188" strokeWidth="8" />
          <path d="M196 258 C 160 250 130 240 100 218" strokeWidth="7" />
          <path d="M178 240 C 150 214 128 196 104 184" strokeWidth="5" />
          <path d="M328 312 C 378 290 424 274 468 226" strokeWidth="15" />
          <path d="M412 286 C 444 250 462 220 482 184" strokeWidth="8" />
          <path d="M448 258 C 486 244 512 232 548 212" strokeWidth="7" />
          <path d="M468 226 C 500 202 520 182 544 166" strokeWidth="5" />
          <path d="M308 278 C 300 220 284 164 302 98" strokeWidth="13" />
          <path d="M302 168 C 272 140 252 118 238 92" strokeWidth="7" />
          <path d="M304 148 C 334 126 356 112 382 96" strokeWidth="7" />
          <path d="M302 98 C 286 76 268 64 252 54" strokeWidth="5" />
          <path d="M302 112 C 330 86 348 70 372 58" strokeWidth="5" />
          <path d="M286 392 C 240 382 200 368 158 336" strokeWidth="10" />
          <path d="M198 368 C 164 356 134 342 108 318" strokeWidth="6" />
          <path d="M162 340 C 140 320 122 304 96 296" strokeWidth="5" />
          <path d="M344 390 C 390 378 432 364 486 324" strokeWidth="10" />
          <path d="M432 362 C 466 350 498 338 528 314" strokeWidth="6" />
          <path d="M484 328 C 510 310 532 298 556 290" strokeWidth="5" />
          <path d="M318 350 C 280 336 240 330 198 318" strokeWidth="7" />
          <path d="M326 348 C 366 334 404 326 446 314" strokeWidth="7" />
        </g>

        {/* Energy flowing from roots through trunk and branches */}
        <g fill="none" strokeLinecap="round">
          <path
            className="kt-svg-flow"
            d="M320 520 C 322 474 318 430 318 388 C 318 340 304 300 306 246 C 307 216 306 192 306 172"
            stroke="url(#ktf-flow)"
            strokeWidth="3.6"
          />
          <path
            className="kt-svg-flow kt-svg-flow--b1"
            d="M310 322 C 264 294 218 282 178 240"
            stroke="#d9f99d"
            strokeWidth="2.4"
          />
          <path
            className="kt-svg-flow kt-svg-flow--b2"
            d="M328 312 C 378 290 424 274 468 226"
            stroke="#bef264"
            strokeWidth="2.4"
          />
          <path
            className="kt-svg-flow kt-svg-flow--b3"
            d="M308 278 C 300 220 284 164 302 98"
            stroke="#d9f99d"
            strokeWidth="2.2"
          />
          <path
            className="kt-svg-flow kt-svg-flow--b4"
            d="M286 392 C 240 382 200 368 158 336"
            stroke="#86efac"
            strokeWidth="2"
          />
          <path
            className="kt-svg-flow kt-svg-flow--b5"
            d="M344 390 C 390 378 432 364 486 324"
            stroke="#86efac"
            strokeWidth="2"
          />
        </g>

        {/* Foliage layers */}
        <g>
          {BACK_CLUSTERS.map((cluster, index) => (
            <Cluster key={`back-${index}`} data={cluster} index={index} />
          ))}
        </g>
        <g>
          {MID_CLUSTERS.map((cluster, index) => (
            <Cluster key={`mid-${index}`} data={cluster} index={index + 5} />
          ))}
        </g>
        <g>
          {FRONT_CLUSTERS.map((cluster, index) => (
            <Cluster key={`front-${index}`} data={cluster} index={index + 11} />
          ))}
        </g>
        <g>
          {SPARK_CLUSTERS.map(([x, y, radius, fill], index) => (
            <circle
              key={`spark-${index}`}
              className="kt-svg-spark"
              cx={x}
              cy={y}
              r={radius}
              fill={fill}
              style={{ "--kt-delay": `${(index % 6) * -0.6}s` }}
            />
          ))}
        </g>

        {/* Glowing knowledge nodes */}
        <g>
          {NODES.map(([x, y, radius], index) => (
            <g
              key={`node-${index}`}
              className="kt-svg-node"
              style={{ "--kt-d": `${(index % 7) * -0.55}s` }}
            >
              <circle cx={x} cy={y} r={radius * 4.2} fill="url(#ktf-node)" />
              <circle cx={x} cy={y} r={radius} fill="#f7fee7" />
              <circle cx={x} cy={y} r={radius * 0.5} fill="#ffffff" />
            </g>
          ))}
        </g>

        {/* Luminous coding emblem embedded in the trunk */}
        <g transform="translate(320 436)">
          <g className="kt-svg-code-badge">
            <rect x="-44" y="-32" width="88" height="64" rx="20" fill="#84cc16" opacity="0.24" filter="url(#ktf-soft)" />
            <rect x="-36" y="-24" width="72" height="48" rx="14" fill="rgba(4, 28, 16, 0.86)" stroke="#bef264" strokeWidth="2" filter="url(#ktf-glow)" />
            <text
              x="0"
              y="7"
              textAnchor="middle"
              fontFamily="ui-monospace, SFMono-Regular, Menlo, Consolas, monospace"
              fontSize="22"
              fontWeight="800"
              fill="#f7fee7"
            >
              {"</>"}
            </text>
          </g>
        </g>

        {/* Floating code glyphs */}
        <g fontFamily="ui-monospace, SFMono-Regular, Menlo, Consolas, monospace" fontWeight="700" fill="#bbf7d0">
          <text className="kt-svg-glyph" x="414" y="118" fontSize="18" opacity="0.5" style={{ "--kt-delay": "-1.2s" }}>
            {"{ }"}
          </text>
          <text className="kt-svg-glyph" x="196" y="146" fontSize="16" opacity="0.46" style={{ "--kt-delay": "-3.1s" }}>
            {"</>"}
          </text>
          <text className="kt-svg-glyph" x="512" y="196" fontSize="17" opacity="0.44" style={{ "--kt-delay": "-2.2s" }}>
            ;
          </text>
          <text className="kt-svg-glyph" x="122" y="316" fontSize="15" opacity="0.4" style={{ "--kt-delay": "-4.4s" }}>
            01
          </text>
        </g>
      </g>

      {/* Floating leaves */}
      <g>
        {LEAVES.map(([x, y, rotation, scale, fill, delay, duration], index) => (
          <g key={`leaf-${index}`} transform={`translate(${x} ${y}) rotate(${rotation}) scale(${scale})`}>
            <g
              className="kt-svg-leaf"
              style={{ "--kt-delay": `${delay}s`, "--kt-dur": `${duration}s` }}
            >
              <path d="M0 0 C 10 -12 26 -12 36 0 C 26 12 10 12 0 0 Z" fill={fill} opacity="0.92" />
              <path d="M2 0 C 12 -2 24 -2 34 0" fill="none" stroke="#f7fee7" strokeOpacity="0.55" strokeWidth="1.2" />
            </g>
          </g>
        ))}
      </g>

      {/* Ambient particles */}
      <g>
        {PARTICLES.map(([x, y, radius, fill, delay, duration, drift], index) => (
          <circle
            key={`particle-${index}`}
            className="kt-svg-particle"
            cx={x}
            cy={y}
            r={radius}
            fill={fill}
            opacity="0.8"
            style={{
              "--kt-delay": `${delay}s`,
              "--kt-dur": `${duration}s`,
              "--kt-x": `${drift}px`,
            }}
          />
        ))}
      </g>
    </svg>
  )
}
