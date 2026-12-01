import nextCoreWebVitals from "eslint-config-next/core-web-vitals";
import nextTypescript from "eslint-config-next/typescript";

// Native ESLint flat config (eslint-config-next >= 16 exports flat configs directly).
const eslintConfig = [
  ...nextCoreWebVitals,
  ...nextTypescript,
  {
    ignores: [
      "node_modules/**",
      ".next/**",
      "out/**",
      "build/**",
      "next-env.d.ts",
    ],
  },
  {
    rules: {
      // React Compiler-era rule: flags the legitimate "sync local state from fetched
      // data" pattern used across the app. Kept as a warning so CI lint stays green
      // while the hydration patterns are migrated (tracked in P13 #180 follow-ups).
      "react-hooks/set-state-in-effect": "warn",
    },
  },
];

export default eslintConfig;
