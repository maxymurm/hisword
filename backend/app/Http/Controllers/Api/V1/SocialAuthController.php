<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Str;
use Illuminate\Validation\ValidationException;

class SocialAuthController extends BaseApiController
{
    /**
     * Authenticate or register a user via Google ID Token or Apple Sign-In JWT.
     */
    public function authenticate(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'provider'    => ['required', 'string', 'in:google,apple'],
            'id_token'    => ['required', 'string'],
            'name'        => ['nullable', 'string', 'max:255'],
            'email'       => ['nullable', 'email', 'max:255'],
            'device_name' => ['nullable', 'string', 'max:100'],
        ]);

        $provider = $validated['provider'];
        $claims = match ($provider) {
            'google' => $this->verifyGoogleToken($validated['id_token']),
            'apple'  => $this->verifyAppleToken($validated['id_token']),
        };

        $email = $claims['email'] ?? $validated['email'] ?? null;
        if (! $email) {
            throw ValidationException::withMessages([
                'id_token' => ['Unable to determine verified email from provider token.'],
            ]);
        }

        $name = $claims['name'] ?? $validated['name'] ?? Str::before($email, '@');
        $avatar = $claims['picture'] ?? null;
        $providerSub = (string) ($claims['sub'] ?? '');
        $providerColumn = $provider === 'google' ? 'social_google_id' : 'social_apple_id';

        $user = $providerSub !== ''
            ? User::where($providerColumn, $providerSub)->orWhere('email', strtolower($email))->first()
            : User::where('email', strtolower($email))->first();

        $isNewUser = false;
        if (! $user) {
            $isNewUser = true;
            $user = User::create([
                'name'              => $name,
                'email'             => strtolower($email),
                'password'          => Hash::make(Str::random(32)),
                'avatar_url'        => $avatar,
                'provider'          => $provider,
                'provider_id'       => $providerSub ?: null,
                $providerColumn     => $providerSub ?: null,
                'email_verified_at' => now(),
                'last_login_at'     => now(),
                'timezone'          => 'UTC',
                'locale'            => 'en',
            ]);
        } else {
            $updates = ['last_login_at' => now()];
            if (! $user->email_verified_at) {
                $updates['email_verified_at'] = now();
            }
            if ($avatar && ! $user->avatar_url) {
                $updates['avatar_url'] = $avatar;
            }
            if ($providerSub !== '' && ! $user->{$providerColumn}) {
                $updates[$providerColumn] = $providerSub;
                $updates['provider'] = $user->provider ?? $provider;
                $updates['provider_id'] = $user->provider_id ?? $providerSub;
            }
            $user->forceFill($updates)->save();
        }

        $token = $user->createToken(
            $validated['device_name'] ?? "mobile-{$provider}"
        )->plainTextToken;

        return $this->success([
            'user'        => $user,
            'token'       => $token,
            'is_new_user' => $isNewUser,
        ], 'Social login successful');
    }

    /**
     * GET /api/v1/auth/social/{provider}/redirect
     */
    public function redirect(string $provider): JsonResponse
    {
        if (! in_array($provider, ['google', 'apple'], true)) {
            return $this->error('Unsupported provider', 422);
        }

        $clientId = (string) config("services.{$provider}.client_id");
        $redirectUri = (string) config("services.{$provider}.redirect", url("/api/v1/auth/social/{$provider}/callback"));

        $url = match ($provider) {
            'google' => 'https://accounts.google.com/o/oauth2/v2/auth?' . http_build_query([
                'client_id' => $clientId,
                'redirect_uri' => $redirectUri,
                'response_type' => 'code',
                'scope' => 'openid email profile',
            ]),
            'apple' => 'https://appleid.apple.com/auth/authorize?' . http_build_query([
                'client_id' => $clientId,
                'redirect_uri' => $redirectUri,
                'response_type' => 'code id_token',
                'scope' => 'name email',
                'response_mode' => 'form_post',
            ]),
        };

        return $this->success(['provider' => $provider, 'redirect_url' => $url]);
    }

    /**
     * DELETE /api/v1/auth/social/{provider}
     */
    public function disconnect(Request $request, string $provider): JsonResponse
    {
        if (! in_array($provider, ['google', 'apple'], true)) {
            return $this->error('Unsupported provider', 422);
        }

        $column = $provider === 'google' ? 'social_google_id' : 'social_apple_id';
        $user = $request->user();
        $updates = [$column => null];
        if ($user->provider === $provider) {
            $updates['provider'] = null;
            $updates['provider_id'] = null;
        }
        $user->forceFill($updates)->save();

        return $this->success($user->fresh(), ucfirst($provider) . ' account disconnected');
    }

    /**
     * Verify a Google ID token via Google's tokeninfo endpoint.
     *
     * @return array<string, mixed>
     */
    protected function verifyGoogleToken(string $idToken): array
    {
        $response = Http::timeout(10)->get('https://oauth2.googleapis.com/tokeninfo', [
            'id_token' => $idToken,
        ]);

        if (! $response->successful()) {
            throw ValidationException::withMessages([
                'id_token' => ['Invalid or expired Google ID token.'],
            ]);
        }

        $payload = $response->json();
        $expectedClientId = config('services.google.client_id');

        if ($expectedClientId && ($payload['aud'] ?? null) !== $expectedClientId) {
            throw ValidationException::withMessages([
                'id_token' => ['Google token audience mismatch.'],
            ]);
        }

        if (($payload['email_verified'] ?? 'false') !== 'true' && ($payload['email_verified'] ?? false) !== true) {
            throw ValidationException::withMessages([
                'id_token' => ['Google account email is not verified.'],
            ]);
        }

        return $payload;
    }

    /**
     * Verify an Apple Sign-In JWT against Apple's public JWKS keys.
     *
     * @return array<string, mixed>
     */
    protected function verifyAppleToken(string $idToken): array
    {
        $parts = explode('.', $idToken);
        if (count($parts) !== 3) {
            throw ValidationException::withMessages([
                'id_token' => ['Malformed Apple identity token.'],
            ]);
        }

        [$headerB64, $payloadB64, $sigB64] = $parts;
        $header = json_decode($this->base64UrlDecode($headerB64), true);
        $payload = json_decode($this->base64UrlDecode($payloadB64), true);

        if (! is_array($header) || ! is_array($payload)) {
            throw ValidationException::withMessages([
                'id_token' => ['Invalid Apple JWT encoding.'],
            ]);
        }

        if (($payload['iss'] ?? '') !== 'https://appleid.apple.com') {
            throw ValidationException::withMessages([
                'id_token' => ['Invalid Apple token issuer.'],
            ]);
        }

        if (($payload['exp'] ?? 0) < time()) {
            throw ValidationException::withMessages([
                'id_token' => ['Apple identity token has expired.'],
            ]);
        }

        $expectedAud = config('services.apple.client_id');
        if ($expectedAud && ($payload['aud'] ?? null) !== $expectedAud) {
            throw ValidationException::withMessages([
                'id_token' => ['Apple token audience mismatch.'],
            ]);
        }

        // Verify RS256 signature against Apple JWKS
        $kid = $header['kid'] ?? null;
        $jwks = Cache::remember('apple_sign_in_jwks', 3600, function () {
            $resp = Http::timeout(10)->get('https://appleid.apple.com/auth/keys');
            return $resp->successful() ? ($resp->json('keys') ?? []) : [];
        });

        $jwk = collect($jwks)->firstWhere('kid', $kid);
        if (! $jwk || ! isset($jwk['n'], $jwk['e'])) {
            throw ValidationException::withMessages([
                'id_token' => ['Apple signing key not found.'],
            ]);
        }

        $pem = $this->jwkToPem($jwk['n'], $jwk['e']);
        $signature = $this->base64UrlDecode($sigB64);
        $verified = openssl_verify("{$headerB64}.{$payloadB64}", $signature, $pem, OPENSSL_ALGO_SHA256);

        if ($verified !== 1) {
            throw ValidationException::withMessages([
                'id_token' => ['Apple identity token signature verification failed.'],
            ]);
        }

        return $payload;
    }

    private function base64UrlDecode(string $input): string
    {
        $remainder = strlen($input) % 4;
        if ($remainder) {
            $input .= str_repeat('=', 4 - $remainder);
        }
        return base64_decode(strtr($input, '-_', '+/')) ?: '';
    }

    /**
     * Build an X.509 SubjectPublicKeyInfo PEM from RSA JWK modulus (n) and exponent (e).
     */
    private function jwkToPem(string $nB64, string $eB64): string
    {
        $n = $this->base64UrlDecode($nB64);
        $e = $this->base64UrlDecode($eB64);

        $nEncoded = $this->asn1Integer($n);
        $eEncoded = $this->asn1Integer($e);
        $rsaPublicKey = $this->asn1Sequence($nEncoded . $eEncoded);

        // rsaEncryption OID 1.2.840.113549.1.1.1 + NULL
        $algorithmId = "\x30\x0d\x06\x09\x2a\x86\x48\x86\xf7\x0d\x01\x01\x01\x05\x00";
        $bitString = "\x03" . $this->asn1Length(strlen($rsaPublicKey) + 1) . "\x00" . $rsaPublicKey;
        $spki = $this->asn1Sequence($algorithmId . $bitString);

        return "-----BEGIN PUBLIC KEY-----\n" . chunk_split(base64_encode($spki), 64, "\n") . "-----END PUBLIC KEY-----\n";
    }

    private function asn1Integer(string $bytes): string
    {
        if (ord($bytes[0]) > 0x7f) {
            $bytes = "\x00" . $bytes;
        }
        return "\x02" . $this->asn1Length(strlen($bytes)) . $bytes;
    }

    private function asn1Sequence(string $content): string
    {
        return "\x30" . $this->asn1Length(strlen($content)) . $content;
    }

    private function asn1Length(int $len): string
    {
        if ($len < 0x80) {
            return chr($len);
        }
        $temp = ltrim(pack('N', $len), "\x00");
        return chr(0x80 | strlen($temp)) . $temp;
    }
}
