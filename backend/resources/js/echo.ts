import Echo from 'laravel-echo';
import Pusher from 'pusher-js';

declare global {
    interface Window {
        Pusher: typeof Pusher;
        Echo?: Echo<'pusher'>;
    }
}

window.Pusher = Pusher;

const reverbKey = import.meta.env.VITE_REVERB_APP_KEY ?? '';

if (reverbKey) {
    try {
        window.Echo = new Echo({
            broadcaster: 'pusher',
            key: reverbKey,
            cluster: import.meta.env.VITE_REVERB_CLUSTER ?? 'mt1',
            wsHost: import.meta.env.VITE_REVERB_HOST ?? window.location.hostname,
            wsPort: Number(import.meta.env.VITE_REVERB_PORT ?? 8080),
            wssPort: Number(import.meta.env.VITE_REVERB_PORT ?? 443),
            forceTLS: (import.meta.env.VITE_REVERB_SCHEME ?? 'https') === 'https',
            enabledTransports: ['ws', 'wss'],
            disableStats: true,
        });
    } catch {
        // Real-time sync degrades gracefully to polling when Reverb is unconfigured.
    }
}
