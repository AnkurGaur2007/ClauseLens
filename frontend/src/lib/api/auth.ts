import { ApiClientError, get, request } from "./client";
import type { User } from "./types";

export interface RegisterInput {
  name: string;
  email: string;
  password: string;
}

export async function fetchCurrentUser(signal?: AbortSignal): Promise<User | null> {
  try {
    return await get<User>("/auth/me", signal);
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      return null;
    }
    throw error;
  }
}

export async function registerUser(input: RegisterInput): Promise<User> {
  const envelope = await request<User>("/auth/register", { method: "POST", body: input });
  return envelope.data as User;
}

export async function loginUser(email: string, password: string): Promise<User> {
  const envelope = await request<User>("/auth/login", { method: "POST", body: { email, password } });
  return envelope.data as User;
}

export async function logoutUser(): Promise<void> {
  await request<null>("/auth/logout", { method: "POST", body: {} });
}
