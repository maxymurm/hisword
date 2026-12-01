<?php

namespace Database\Seeders;

use App\Models\Song;
use App\Models\SongBook;
use Illuminate\Database\Seeder;

class HymnalSeeder extends Seeder
{
    public function run(): void
    {
        $classic = SongBook::updateOrCreate(
            ['slug' => 'classic-hymns'],
            [
                'title'       => 'Classic Christian Hymns',
                'description' => 'Timeless public-domain hymns of faith, worship, and praise.',
                'language'    => 'en',
                'is_active'   => true,
            ]
        );

        $hymns = [
            [
                'number' => 1,
                'title'  => 'Amazing Grace',
                'author' => 'John Newton (1779)',
                'tune'   => 'NEW BRITAIN',
                'key'    => 'G Major',
                'meter'  => 'CM',
                'scripture_ref' => '1Chr 17:16',
                'lyrics' => "1. Amazing grace! how sweet the sound,\nThat saved a wretch like me!\nI once was lost, but now am found,\nWas blind, but now I see.\n\n2. 'Twas grace that taught my heart to fear,\nAnd grace my fears relieved;\nHow precious did that grace appear\nThe hour I first believed!\n\n3. Through many dangers, toils, and snares,\nI have already come;\n'Tis grace hath brought me safe thus far,\nAnd grace will lead me home.\n\n4. When we've been there ten thousand years,\nBright shining as the sun,\nWe've no less days to sing God's praise\nThan when we'd first begun.",
            ],
            [
                'number' => 2,
                'title'  => 'Holy, Holy, Holy! Lord God Almighty',
                'author' => 'Reginald Heber (1826)',
                'tune'   => 'NICAEA',
                'key'    => 'D Major',
                'meter'  => '11.12.12.10',
                'scripture_ref' => 'Rev 4:8',
                'lyrics' => "1. Holy, holy, holy! Lord God Almighty!\nEarly in the morning our song shall rise to Thee;\nHoly, holy, holy! merciful and mighty!\nGod in three Persons, blessed Trinity!\n\n2. Holy, holy, holy! all the saints adore Thee,\nCasting down their golden crowns around the glassy sea;\nCherubim and seraphim falling down before Thee,\nWho wert, and art, and evermore shalt be.\n\n3. Holy, holy, holy! though the darkness hide Thee,\nThough the eye of sinful man Thy glory may not see;\nOnly Thou art holy; there is none beside Thee,\nPerfect in pow'r, in love, and purity.\n\n4. Holy, holy, holy! Lord God Almighty!\nAll Thy works shall praise Thy Name, in earth, and sky, and sea;\nHoly, holy, holy! merciful and mighty!\nGod in three Persons, blessed Trinity!",
            ],
            [
                'number' => 3,
                'title'  => 'It Is Well with My Soul',
                'author' => 'Horatio G. Spafford (1873)',
                'tune'   => 'VILLE DU HAVRE',
                'key'    => 'C Major',
                'meter'  => '11.8.11.9 with Refrain',
                'scripture_ref' => '2Kgs 4:26',
                'lyrics' => "1. When peace, like a river, attendeth my way,\nWhen sorrows like sea billows roll;\nWhatever my lot, Thou hast taught me to say,\nIt is well, it is well with my soul.\n\nRefrain:\nIt is well with my soul,\nIt is well, it is well with my soul.\n\n2. My sin—oh, the bliss of this glorious thought!—\nMy sin, not in part but the whole,\nIs nailed to the cross, and I bear it no more,\nPraise the Lord, praise the Lord, O my soul!\n\n3. And Lord, haste the day when the faith shall be sight,\nThe clouds be rolled back as a scroll;\nThe trump shall resound, and the Lord shall descend,\nEven so, it is well with my soul.",
            ],
            [
                'number' => 4,
                'title'  => 'Blessed Assurance',
                'author' => 'Fanny J. Crosby (1873)',
                'tune'   => 'ASSURANCE',
                'key'    => 'D Major',
                'meter'  => '9.10.9.9 with Refrain',
                'scripture_ref' => 'Heb 10:22',
                'lyrics' => "1. Blessed assurance, Jesus is mine!\nOh, what a foretaste of glory divine!\nHeir of salvation, purchase of God,\nBorn of His Spirit, washed in His blood.\n\nRefrain:\nThis is my story, this is my song,\nPraising my Savior all the day long;\nThis is my story, this is my song,\nPraising my Savior all the day long.\n\n2. Perfect submission, perfect delight,\nVisions of rapture now burst on my sight;\nAngels descending bring from above\nEchoes of mercy, whispers of love.\n\n3. Perfect submission, all is at rest,\nI in my Savior am happy and blest,\nWatching and waiting, looking above,\nFilled with His goodness, lost in His love.",
            ],
            [
                'number' => 5,
                'title'  => 'Be Thou My Vision',
                'author' => 'Dallan Forgaill (8th c.), tr. Eleanor Hull',
                'tune'   => 'SLANE',
                'key'    => 'Eb Major',
                'meter'  => '10.10.10.10',
                'scripture_ref' => 'Ps 27:1',
                'lyrics' => "1. Be Thou my Vision, O Lord of my heart;\nNaught be all else to me, save that Thou art—\nThou my best thought, by day or by night,\nWaking or sleeping, Thy presence my light.\n\n2. Be Thou my Wisdom, and Thou my true Word;\nI ever with Thee and Thou with me, Lord;\nThou my great Father, and I Thy true son;\nThou in me dwelling, and I with Thee one.\n\n3. High King of heaven, my victory won,\nMay I reach heaven's joys, O bright heav'n's Sun!\nHeart of my own heart, whatever befall,\nStill be my Vision, O Ruler of all.",
            ],
            [
                'number' => 6,
                'title'  => 'A Mighty Fortress Is Our God',
                'author' => 'Martin Luther (1529)',
                'tune'   => 'EIN FESTE BURG',
                'key'    => 'C Major',
                'meter'  => '8.7.8.7.6.6.6.6.7',
                'scripture_ref' => 'Ps 46:1',
                'lyrics' => "1. A mighty fortress is our God,\nA bulwark never failing;\nOur helper He, amid the flood\nOf mortal ills prevailing.\nFor still our ancient foe\nDoth seek to work us woe;\nHis craft and power are great,\nAnd, armed with cruel hate,\nOn earth is not his equal.\n\n2. Did we in our own strength confide,\nOur striving would be losing;\nWere not the right Man on our side,\nThe Man of God's own choosing.\nDost ask who that may be?\nChrist Jesus, it is He;\nLord Sabaoth, His name,\nFrom age to age the same,\nAnd He must win the battle.",
            ],
            [
                'number' => 7,
                'title'  => 'Come, Thou Fount of Every Blessing',
                'author' => 'Robert Robinson (1758)',
                'tune'   => 'NETTLETON',
                'key'    => 'D Major',
                'meter'  => '8.7.8.7 D',
                'scripture_ref' => '1Sam 7:12',
                'lyrics' => "1. Come, Thou Fount of every blessing,\nTune my heart to sing Thy grace;\nStreams of mercy, never ceasing,\nCall for songs of loudest praise.\nTeach me some melodious sonnet,\nSung by flaming tongues above;\nPraise the mount! I'm fixed upon it,\nMount of Thy redeeming love.\n\n2. Here I raise my Ebenezer;\nHither by Thy help I'm come;\nAnd I hope, by Thy good pleasure,\nSafely to arrive at home.\nJesus sought me when a stranger,\nWandering from the fold of God;\nHe, to rescue me from danger,\nInterposed His precious blood.",
            ],
            [
                'number' => 8,
                'title'  => 'What a Friend We Have in Jesus',
                'author' => 'Joseph M. Scriven (1855)',
                'tune'   => 'CONVERSE',
                'key'    => 'F Major',
                'meter'  => '8.7.8.7 D',
                'scripture_ref' => 'John 15:15',
                'lyrics' => "1. What a Friend we have in Jesus,\nAll our sins and griefs to bear!\nWhat a privilege to carry\nEverything to God in prayer!\nOh, what peace we often forfeit,\nOh, what needless pain we bear,\nAll because we do not carry\nEverything to God in prayer!\n\n2. Have we trials and temptations?\nIs there trouble anywhere?\nWe should never be discouraged—\nTake it to the Lord in prayer.\nCan we find a friend so faithful,\nWho will all our sorrows share?\nJesus knows our every weakness;\nTake it to the Lord in prayer.",
            ],
        ];

        foreach ($hymns as $hymn) {
            Song::updateOrCreate(
                ['song_book_id' => $classic->id, 'number' => $hymn['number']],
                $hymn
            );
        }
    }
}
