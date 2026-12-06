<?php

use App\Providers\NativeAppServiceProvider;

return [
    /**
     * The version of HisWord Desktop.
     * Increment this value every time you publish a new desktop release.
     */
    'version' => env('NATIVEPHP_APP_VERSION', '1.0.0'),

    /**
     * Reverse-domain application identifier matching Android/iOS package ID.
     */
    'app_id' => env('NATIVEPHP_APP_ID', 'com.adventdigital.hisword'),

    /**
     * Custom OS deep-link scheme (hisword://read/KJV/John/3).
     */
    'deeplink_scheme' => env('NATIVEPHP_DEEPLINK_SCHEME', 'hisword'),

    'author' => env('NATIVEPHP_APP_AUTHOR', 'Advent Digital'),
    'copyright' => env('NATIVEPHP_APP_COPYRIGHT', 'Copyright © 2026 Advent Digital'),
    'description' => env('NATIVEPHP_APP_DESCRIPTION', 'HisWord — Offline-First SWORD Bible Study Desktop App'),
    'website' => env('NATIVEPHP_APP_WEBSITE', 'https://github.com/maxymurm/hisword'),

    'repository' => [
        'type' => env('NATIVEPHP_REPOSITORY_TYPE', 'git'),
        'url' => env('NATIVEPHP_REPOSITORY_URL', 'https://github.com/maxymurm/hisword.git'),
    ],

    'provider' => NativeAppServiceProvider::class,

    /**
     * Strip sensitive server/cloud secrets before bundling desktop installers.
     */
    'cleanup_env_keys' => [
        'AWS_*',
        'AZURE_*',
        'GITHUB_*',
        'DO_SPACES_*',
        'FIREBASE_*',
        'GOOGLE_*',
        'APPLE_*',
        'SENTRY_*',
        'FORGE_*',
        '*_SECRET',
        'BIFROST_*',
        'NATIVEPHP_UPDATER_PATH',
        'NATIVEPHP_APPLE_ID',
        'NATIVEPHP_APPLE_ID_PASS',
        'NATIVEPHP_APPLE_TEAM_ID',
        'NATIVEPHP_AZURE_PUBLISHER_NAME',
        'NATIVEPHP_AZURE_ENDPOINT',
        'NATIVEPHP_AZURE_CERTIFICATE_PROFILE_NAME',
        'NATIVEPHP_AZURE_CODE_SIGNING_ACCOUNT_NAME',
    ],

    'cleanup_exclude_files' => [
        'build',
        'temp',
        'content',
        'node_modules',
        'test-results',
        'playwright-report',
        '*/tests',
    ],

    'updater' => [
        'enabled' => env('NATIVEPHP_UPDATER_ENABLED', true),
        'auto_download' => env('NATIVEPHP_UPDATER_AUTO_DOWNLOAD', true),
        'auto_install_on_app_quit' => env('NATIVEPHP_AUTO_INSTALL_ON_APP_QUIT', true),
        'channel' => env('NATIVEPHP_UPDATER_CHANNEL'),
        'default' => env('NATIVEPHP_UPDATER_PROVIDER', 'github'),

        'providers' => [
            'github' => [
                'driver' => 'github',
                'repo' => env('GITHUB_REPO', 'hisword'),
                'owner' => env('GITHUB_OWNER', 'maxymurm'),
                'token' => env('GITHUB_TOKEN'),
                'vPrefixedTagName' => env('GITHUB_V_PREFIXED_TAG_NAME', true),
                'private' => env('GITHUB_PRIVATE', false),
                'autoupdate_token' => env('GITHUB_AUTOUPDATE_TOKEN'),
                'channel' => env('GITHUB_CHANNEL', 'latest'),
                'releaseType' => env('GITHUB_RELEASE_TYPE', 'draft'),
            ],

            's3' => [
                'driver' => 's3',
                'key' => env('AWS_ACCESS_KEY_ID'),
                'secret' => env('AWS_SECRET_ACCESS_KEY'),
                'region' => env('AWS_DEFAULT_REGION'),
                'bucket' => env('AWS_BUCKET'),
                'endpoint' => env('AWS_ENDPOINT'),
                'path' => env('NATIVEPHP_UPDATER_PATH', null),
                'public_url' => env('AWS_PUBLIC_URL'),
            ],

            'spaces' => [
                'driver' => 'spaces',
                'key' => env('DO_SPACES_KEY_ID'),
                'secret' => env('DO_SPACES_SECRET_ACCESS_KEY'),
                'name' => env('DO_SPACES_NAME'),
                'region' => env('DO_SPACES_REGION'),
                'path' => env('NATIVEPHP_UPDATER_PATH', null),
            ],
        ],
    ],

    'queue_workers' => [
        'default' => [
            'queues' => ['default'],
            'memory_limit' => 256,
            'timeout' => 120,
            'sleep' => 3,
        ],
    ],

    'watchdog' => [
        'enabled' => env('NATIVEPHP_WATCHDOG_ENABLED', true),
        'interval' => 30,
        'timeout' => 10,
        'misses' => 3,
    ],

    'prebuild' => [
        'npm run build',
    ],

    'postbuild' => [],

    'nsis' => [
        'delete_app_data_on_uninstall' => env('NATIVEPHP_NSIS_DELETE_APP_DATA', false),
    ],

    'binary_path' => env('NATIVEPHP_PHP_BINARY_PATH', null),
];
