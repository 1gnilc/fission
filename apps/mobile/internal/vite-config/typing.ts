type EnvironmentVariables = Partial<ImportMetaEnv>;

interface Environment {
  base: string;
  port: number;
  proxyTargetPort: number;
}

export type { Environment, EnvironmentVariables };
