import { z } from 'zod';

/** Same rules as the backend's ValidationPatterns, so most errors show before a round trip. */
export const PHONE = /^[6-9]\d{9}$/;
export const PINCODE = /^[1-9]\d{5}$/;
export const GSTIN = /^\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/;
export const PAN = /^[A-Z]{5}\d{4}[A-Z]$/;
export const PASSWORD = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,72}$/;
export const VEHICLE_NUMBER = /^[A-Z]{2}\d{1,2}[A-Z]{0,3}\d{4}$/;
export const COUPON_CODE = /^[A-Z0-9_-]{3,30}$/;

export const phoneSchema = z.string().regex(PHONE, 'Enter a 10-digit Indian mobile number');
export const passwordSchema = z
  .string()
  .regex(PASSWORD, '8-72 characters with upper and lower case letters, a digit and a symbol');
export const emailSchema = z.email('Enter a valid email address').max(150);
export const nameSchema = z.string().trim().min(1, 'Required').max(50);

export const registerSchema = z.object({
  firstName: nameSchema,
  lastName: nameSchema,
  email: emailSchema,
  phone: phoneSchema,
  password: passwordSchema,
});
export type RegisterForm = z.infer<typeof registerSchema>;
