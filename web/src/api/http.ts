import axios, { AxiosError } from 'axios';
import { ElMessage } from 'element-plus';
import type { ApiResponse } from '@/types/models';

interface RequestConfig {
  silent?: boolean;
}

type RequestOptions = RequestConfig & Record<string, unknown>;

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: Number(import.meta.env.VITE_REQUEST_TIMEOUT || 20000),
  withCredentials: true,
});

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    const message =
      (error.response?.data as { message?: string } | undefined)?.message ||
      error.message ||
      '网络异常，请稍后重试';
    throw new Error(message);
  },
);

function unwrapResponse<T>(promise: Promise<{ data: ApiResponse<T> }>) {
  return promise.then((response) => {
    const payload = response.data;
    if (typeof payload?.code === 'number' && payload.code !== 0) {
      throw new Error(payload.message || '请求失败');
    }
    return payload.data;
  });
}

function withError<T>(promise: Promise<T>, options?: RequestOptions) {
  return promise.catch((error: Error) => {
    if (!options?.silent) {
      ElMessage.error(error.message || '请求失败');
    }
    throw error;
  });
}

export function get<T>(url: string, params?: Record<string, unknown>, options?: RequestOptions) {
  return withError<T>(unwrapResponse<T>(http.get(url, { params }) as Promise<{ data: ApiResponse<T> }>), options);
}

export function post<T>(url: string, data?: unknown, options?: RequestOptions) {
  return withError<T>(unwrapResponse<T>(http.post(url, data) as Promise<{ data: ApiResponse<T> }>), options);
}

export function upload<T>(url: string, formData: FormData, options?: RequestOptions) {
  return withError<T>(
    unwrapResponse<T>(
      http.post(url, formData, {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }) as Promise<{ data: ApiResponse<T> }>,
    ),
    options,
  );
}
