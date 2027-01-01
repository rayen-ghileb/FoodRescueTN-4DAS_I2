import { HttpContext, HttpContextToken } from '@angular/common/http';

/** For a page that handles "not found" itself, such as a profile that is not created yet. */
export const ALLOW_404 = new HttpContextToken<boolean>(() => false);
export const allow404 = () => new HttpContext().set(ALLOW_404, true);
