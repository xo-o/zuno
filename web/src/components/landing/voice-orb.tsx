"use client";

import { type RefObject, useEffect, useRef } from "react";
import { cn } from "@/lib/utils";

export type VoiceOrbState =
  | "idle"
  | "connecting"
  | "listening"
  | "thinking"
  | "speaking"
  | "error";

type Rgb = [number, number, number];
type Palette = [Rgb, Rgb, Rgb];

interface VoiceOrbProps {
  state: VoiceOrbState;
  size?: number;
  isMuted?: boolean;
  customColors?: string[];
  className?: string;
}

const CANVAS_SIZE = 352;
const FRAME_MS = 16;

const HALOS: Record<VoiceOrbState, string> = {
  idle: "#55cfff",
  connecting: "#818cf8",
  listening: "#38bdf8",
  thinking: "#a78bfa",
  speaking: "#22d3ee",
  error: "#ef4444",
};

const FLOW: Record<VoiceOrbState, number> = {
  idle: 0.25,
  connecting: 0.55,
  listening: 0.72,
  thinking: 1.45,
  speaking: 1.15,
  error: 0.14,
};

const TURBULENCE: Record<VoiceOrbState, number> = {
  idle: 0.14,
  connecting: 0.36,
  listening: 0.48,
  thinking: 0.96,
  speaking: 0.75,
  error: 0.28,
};

// Idle uses Zuno Blue Orb (#2E90DF, #55CFFF, #B8DCFC) from ZunoAI-V2 Figma.
const PALETTES: Record<VoiceOrbState, Palette> = {
  idle: [
    [0.18, 0.565, 0.875],
    [0.333, 0.812, 1.0],
    [0.722, 0.863, 0.988],
  ],
  connecting: [
    [0.24, 0.31, 0.92],
    [0.48, 0.56, 0.98],
    [0.9, 0.94, 1.0],
  ],
  listening: [
    [0.1, 0.4, 0.96],
    [0.3, 0.68, 1],
    [0.92, 0.97, 1],
  ],
  thinking: [
    [0.42, 0.3, 0.95],
    [0.66, 0.55, 1],
    [0.95, 0.93, 1],
  ],
  speaking: [
    [0.05, 0.52, 0.96],
    [0.25, 0.82, 0.98],
    [1, 1, 1],
  ],
  error: [
    [0.52, 0.08, 0.14],
    [0.88, 0.21, 0.24],
    [1.0, 0.72, 0.69],
  ],
};

function hexToRgbUnit(hex: string): Rgb {
  const clean = hex.replace("#", "");
  const full =
    clean.length === 3
      ? clean
          .split("")
          .map((c) => c + c)
          .join("")
      : clean;
  const n = Number.parseInt(full, 16);
  if (Number.isNaN(n)) return [0.33, 0.81, 1];
  return [((n >> 16) & 255) / 255, ((n >> 8) & 255) / 255, (n & 255) / 255];
}

const mixRgb = (from: Rgb, to: Rgb, amount: number): Rgb => [
  from[0] + (to[0] - from[0]) * amount,
  from[1] + (to[1] - from[1]) * amount,
  from[2] + (to[2] - from[2]) * amount,
];

function buildCustomPalette(colors?: string[]): Palette | null {
  if (!colors || colors.length === 0) return null;
  const a = hexToRgbUnit(colors[0]);
  const b = colors[1] ? hexToRgbUnit(colors[1]) : mixRgb(a, [1, 1, 1], 0.25);
  const c = colors[2] ? hexToRgbUnit(colors[2]) : mixRgb(b, [1, 1, 1], 0.55);
  return [a, b, c];
}

const VERTEX =
  "attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }";

const FRAGMENT = `precision mediump float;
uniform float size, phase, rawTime, turbulence, pulse;
uniform float u_connecting, u_listening, u_thinking, u_speaking, u_error, u_muted;
uniform vec3 deep, mid, light;
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p), u = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}
float fbm(vec2 p) {
  float sum = 0.0, weight = 0.5;
  for (int i = 0; i < 3; i++) { sum += noise(p) * weight; p = p * 2.03 + 17.0; weight *= 0.5; }
  return sum;
}
void main() {
  vec2 uv = (gl_FragCoord.xy * 2.0 - size) / size;
  float radius = 0.99;
  float edge = 1.0 - smoothstep(radius - 0.024, radius, length(uv));
  vec2 s = uv / radius;
  float r = length(s);
  float z = sqrt(max(0.0, 1.0 - dot(s, s)));
  vec2 q = s / (1.0 + z) * 1.35;

  if (u_thinking > 0.001) {
    float twist = u_thinking * ((1.15 - r) * 1.65 + rawTime * 0.78);
    float ct = cos(twist);
    float st = sin(twist);
    q = mat2(ct, -st, st, ct) * q;
  }

  vec2 warp = vec2(fbm(q + phase * 0.5), fbm(q + vec2(5.2, 1.3) - phase * 0.4));
  float cloud = fbm(q + warp * (1.4 + turbulence * 1.4) + vec2(0.0, phase * 0.6));

  vec3 dCol = mix(deep, vec3(0.50, 0.07, 0.13), u_error * 0.85);
  vec3 mCol = mix(mid, vec3(0.88, 0.21, 0.24), u_error * 0.85);
  vec3 lCol = mix(light, vec3(1.0, 0.76, 0.73), u_error * 0.82);

  vec3 colour = mix(dCol, mCol, smoothstep(0.2, 0.7, cloud + s.y * 0.2));
  colour = mix(colour, lCol, smoothstep(0.36, 0.86, cloud + s.y * 0.3));

  if (u_connecting > 0.001) {
    float angle = atan(s.y, s.x);
    float sweep = pow(0.5 + 0.5 * cos(angle - rawTime * 3.2), 3.0);
    float sonar = 0.5 + 0.5 * sin(r * 13.0 - rawTime * 4.8);
    float ringMask = smoothstep(0.2, 0.92, r) * (1.0 - smoothstep(0.8, 1.0, r));
    colour = mix(colour, lCol, clamp((sweep * 0.52 + sonar * 0.32) * ringMask * u_connecting, 0.0, 0.65));
  }

  if (u_listening > 0.001) {
    float listenStrength = u_listening * (1.0 - u_muted * 0.65);
    float inwardWave = 0.5 + 0.5 * sin(r * 12.0 + rawTime * 4.2);
    float coreFocus = exp(-r * r * 4.5);
    colour = mix(colour, lCol, clamp(listenStrength * (inwardWave * 0.16 + coreFocus * 0.14), 0.0, 0.4));
    colour = mix(colour, colour * 0.78, u_listening * u_muted * 0.45);
  }

  if (u_thinking > 0.001) {
    vec2 orbA = vec2(cos(rawTime * 2.1), sin(rawTime * 2.1)) * 0.38;
    vec2 orbB = vec2(cos(-rawTime * 1.6 + 2.1), sin(-rawTime * 1.6 + 2.1)) * 0.44;
    float caustic = exp(-dot(s - orbA, s - orbA) * 7.5)
                  + exp(-dot(s - orbB, s - orbB) * 6.5);
    colour = mix(colour, lCol, clamp(caustic * 0.38 * u_thinking, 0.0, 0.52));
  }

  if (u_speaking > 0.001) {
    float voiceWave = 0.5 + 0.5 * sin(r * 11.5 - rawTime * 8.4);
    float coreBloom = exp(-r * r * 2.8) * (0.3 + pulse * 0.7);
    colour = mix(colour, lCol, clamp((voiceWave * 0.24 * (0.4 + pulse * 0.6) + coreBloom * 0.42) * u_speaking, 0.0, 0.72));
  }

  if (u_error > 0.001) {
    float vignette = smoothstep(0.45, 1.0, r);
    colour = mix(colour, vec3(0.28, 0.03, 0.06), vignette * 0.35 * u_error);
  }

  float rimBoost = 0.18 + u_listening * (1.0 - u_muted) * 0.08 + u_speaking * pulse * 0.14;
  colour += pow(1.0 - z, 3.0) * rimBoost;
  gl_FragColor = vec4(colour * edge, edge);
}`;

function compileShader(
  gl: WebGLRenderingContext,
  type: number,
  source: string,
) {
  const shader = gl.createShader(type);
  if (!shader) return null;
  gl.shaderSource(shader, source);
  gl.compileShader(shader);
  if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
    gl.deleteShader(shader);
    return null;
  }
  return shader;
}

function createProgram(gl: WebGLRenderingContext) {
  const vertexShader = compileShader(gl, gl.VERTEX_SHADER, VERTEX);
  const fragmentShader = compileShader(gl, gl.FRAGMENT_SHADER, FRAGMENT);
  const program = gl.createProgram();
  const buffer = gl.createBuffer();

  if (!vertexShader || !fragmentShader || !program || !buffer) {
    if (program) gl.deleteProgram(program);
    if (buffer) gl.deleteBuffer(buffer);
    if (vertexShader) gl.deleteShader(vertexShader);
    if (fragmentShader) gl.deleteShader(fragmentShader);
    return null;
  }

  gl.attachShader(program, vertexShader);
  gl.attachShader(program, fragmentShader);
  gl.linkProgram(program);

  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
    gl.deleteProgram(program);
    gl.deleteBuffer(buffer);
    gl.deleteShader(vertexShader);
    gl.deleteShader(fragmentShader);
    return null;
  }

  gl.useProgram(program);
  gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
  gl.bufferData(
    gl.ARRAY_BUFFER,
    new Float32Array([-1, -1, 3, -1, -1, 3]),
    gl.STATIC_DRAW,
  );
  const posLoc = gl.getAttribLocation(program, "p");
  if (posLoc >= 0) {
    gl.enableVertexAttribArray(posLoc);
    gl.vertexAttribPointer(posLoc, 2, gl.FLOAT, false, 0, 0);
  }
  gl.uniform1f(gl.getUniformLocation(program, "size"), CANVAS_SIZE);

  return {
    program,
    destroy: () => {
      gl.deleteProgram(program);
      gl.deleteBuffer(buffer);
      gl.deleteShader(vertexShader);
      gl.deleteShader(fragmentShader);
    },
  };
}

function useVoiceOrbRenderer(
  canvas: RefObject<HTMLCanvasElement | null>,
  halo: RefObject<HTMLSpanElement | null>,
  state: VoiceOrbState,
  isMuted: boolean,
  customColors?: string[],
) {
  const live = useRef({ state, isMuted, customColors });

  useEffect(() => {
    live.current = { state, isMuted, customColors };
  }, [state, isMuted, customColors]);

  useEffect(() => {
    const canvasEl = canvas.current;
    const gl = canvasEl?.getContext("webgl", {
      premultipliedAlpha: true,
      alpha: true,
    });
    if (!gl || gl.isContextLost() || !canvasEl) return;

    const compiled = createProgram(gl);
    if (!compiled) return;
    const { program, destroy } = compiled;
    const uniform = (name: string) => gl.getUniformLocation(program, name);

    const motionQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
    let isReduced = motionQuery.matches;
    const onMotionChange = () => {
      isReduced = motionQuery.matches;
    };
    motionQuery.addEventListener("change", onMotionChange);

    let palette =
      buildCustomPalette(live.current.customColors) ??
      PALETTES[live.current.state];
    let turbulence = TURBULENCE[live.current.state];
    let phase = 0;
    let rawTime = 0;
    const initialState = live.current.state;
    let connectingWeight = initialState === "connecting" ? 1 : 0;
    let listeningWeight = initialState === "listening" ? 1 : 0;
    let thinkingWeight = initialState === "thinking" ? 1 : 0;
    let speakingWeight = initialState === "speaking" ? 1 : 0;
    let errorWeight = initialState === "error" ? 1 : 0;
    let mutedWeight = live.current.isMuted ? 1 : 0;
    let frame = 0;
    let last = performance.now();

    const clamp01 = (v: number) => Math.min(1, Math.max(0, v));
    const approach = (curr: number, target: number, rate: number) =>
      curr + (target - curr) * rate;

    const tick = (now: number) => {
      if (gl.isContextLost()) return;
      if (now - last < FRAME_MS) {
        frame = requestAnimationFrame(tick);
        return;
      }

      const current = live.current;
      const seconds = Math.min(0.1, (now - last) / 1000);
      last = now;

      const target =
        buildCustomPalette(current.customColors) ?? PALETTES[current.state];
      const mutedListening = current.isMuted && current.state === "listening";
      const targetFlow = mutedListening ? 0.3 : FLOW[current.state];
      const targetTurbulence = mutedListening
        ? 0.2
        : TURBULENCE[current.state];

      const blend = isReduced ? 1 : Math.min(1, seconds * 8);
      connectingWeight = approach(
        connectingWeight,
        current.state === "connecting" ? 1 : 0,
        blend,
      );
      listeningWeight = approach(
        listeningWeight,
        current.state === "listening" ? 1 : 0,
        blend,
      );
      thinkingWeight = approach(
        thinkingWeight,
        current.state === "thinking" ? 1 : 0,
        blend,
      );
      speakingWeight = approach(
        speakingWeight,
        current.state === "speaking" ? 1 : 0,
        blend,
      );
      errorWeight = approach(
        errorWeight,
        current.state === "error" ? 1 : 0,
        blend,
      );
      mutedWeight = approach(mutedWeight, current.isMuted ? 1 : 0, blend);

      turbulence += ((isReduced ? 0 : targetTurbulence) - turbulence) * 0.08;
      if (!isReduced) {
        phase += seconds * targetFlow;
        rawTime += seconds;
      }

      palette = [
        mixRgb(palette[0], target[0], 0.08),
        mixRgb(palette[1], target[1], 0.08),
        mixRgb(palette[2], target[2], 0.08),
      ];

      const idleWeight = clamp01(
        1 -
          connectingWeight -
          listeningWeight -
          thinkingWeight -
          speakingWeight -
          errorWeight,
      );

      const speechEnv = isReduced
        ? 0.5
        : clamp01(
            0.46 +
              0.32 * Math.sin(rawTime * 6.4) +
              0.22 * Math.sin(rawTime * 10.7) +
              0.18 * Math.sin(rawTime * 3.1),
          );
      const connectEnv = isReduced
        ? 0.5
        : 0.5 + 0.5 * Math.sin(rawTime * 3.2);
      const listenEnv = isReduced
        ? 0.5
        : 0.5 + 0.5 * Math.sin(rawTime * 2.4);
      const thinkEnv = isReduced ? 0.5 : 0.5 + 0.5 * Math.sin(rawTime * 3.0);

      const pulse =
        speakingWeight * speechEnv +
        connectingWeight * connectEnv +
        listeningWeight * listenEnv +
        thinkingWeight * thinkEnv;

      const idleScale = isReduced
        ? 1
        : 1 + 0.014 * Math.sin(rawTime * 1.35);
      const connectScale = isReduced ? 1 : 0.96 + 0.055 * connectEnv;
      const listenScale = isReduced
        ? 1
        : (0.982 + 0.034 * listenEnv) * (1 - mutedWeight * 0.04);
      const thinkScale = isReduced ? 1 : 0.992 + 0.026 * thinkEnv;
      const speakScale = isReduced ? 1 : 0.97 + speechEnv * 0.11;
      const errorScale = isReduced
        ? 1
        : 1 + 0.01 * Math.sin(rawTime * 1.1);

      const scale =
        idleWeight * idleScale +
        connectingWeight * connectScale +
        listeningWeight * listenScale +
        thinkingWeight * thinkScale +
        speakingWeight * speakScale +
        errorWeight * errorScale;

      canvasEl.style.transform = `scale(${scale.toFixed(4)})`;

      const haloEl = halo.current;
      if (haloEl) {
        const haloOpacity =
          idleWeight * 0.24 +
          connectingWeight * (0.2 + 0.18 * connectEnv) +
          listeningWeight *
            ((0.34 + 0.1 * listenEnv) * (1 - mutedWeight * 0.55)) +
          thinkingWeight * (0.3 + 0.1 * thinkEnv) +
          speakingWeight * (0.32 + 0.24 * speechEnv) +
          errorWeight * 0.28;
        const haloScale = scale * (1 + speakingWeight * speechEnv * 0.08);
        haloEl.style.opacity = haloOpacity.toFixed(3);
        haloEl.style.transform = `scale(${haloScale.toFixed(4)})`;
      }

      gl.uniform1f(uniform("phase"), phase);
      gl.uniform1f(uniform("rawTime"), rawTime);
      gl.uniform1f(uniform("turbulence"), turbulence);
      gl.uniform1f(uniform("pulse"), pulse);
      gl.uniform1f(uniform("u_connecting"), connectingWeight);
      gl.uniform1f(uniform("u_listening"), listeningWeight);
      gl.uniform1f(uniform("u_thinking"), thinkingWeight);
      gl.uniform1f(uniform("u_speaking"), speakingWeight);
      gl.uniform1f(uniform("u_error"), errorWeight);
      gl.uniform1f(uniform("u_muted"), mutedWeight);
      gl.uniform3fv(uniform("deep"), palette[0]);
      gl.uniform3fv(uniform("mid"), palette[1]);
      gl.uniform3fv(uniform("light"), palette[2]);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
      frame = requestAnimationFrame(tick);
    };

    frame = requestAnimationFrame(tick);

    return () => {
      cancelAnimationFrame(frame);
      motionQuery.removeEventListener("change", onMotionChange);
      destroy();
    };
  }, [canvas, halo]);
}

/** Zuno Blue Voice Orb (`voice-orb-1` shader port from `zuno-orb`). */
export function VoiceOrb({
  state,
  size = 188,
  isMuted = false,
  customColors,
  className,
}: VoiceOrbProps) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const halo = useRef<HTMLSpanElement>(null);

  useVoiceOrbRenderer(canvas, halo, state, isMuted, customColors);

  const haloColor =
    state === "error"
      ? HALOS.error
      : customColors && customColors.length > 0
        ? customColors[0]
        : HALOS[state];

  return (
    <div
      className={cn("relative shrink-0", className)}
      style={{ width: `${size}px`, height: `${size}px` }}
    >
      <span
        ref={halo}
        aria-hidden="true"
        className="pointer-events-none absolute inset-6 rounded-full opacity-30 blur-2xl transition-colors duration-300"
        style={{ backgroundColor: haloColor }}
      />
      <canvas
        ref={canvas}
        aria-hidden="true"
        width={CANVAS_SIZE}
        height={CANVAS_SIZE}
        className="relative block size-full origin-center rounded-full"
      />
    </div>
  );
}
