import { setupServer } from 'msw/node';

/** Fake backend at the network level: the app's real fetch code runs, only the server is fake. */
export const server = setupServer();

export const QUOTE_URL = `${window.location.origin}/api/v1/quotes`;
