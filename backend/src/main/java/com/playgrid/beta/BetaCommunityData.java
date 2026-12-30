package com.playgrid.beta;

import java.util.List;

/**
 * Curated fictional Tamil Nadu community catalog for deterministic 100-account Beta Community seeding.
 * All names, venues, and emails (@example.com) are strictly fictional. Zero real people or scraped data.
 */
final class BetaCommunityData {
    private BetaCommunityData() {}

    record PersonSeed(String first, String last, String username, String districtCode, String primarySport,
                      String secondarySport, String skill, String position, String availability, String bio,
                      boolean lookingForTeam, boolean guestAvail, boolean hasCover, boolean venueOwnerRole) {}

    static final String[] FIRST_NAMES = {
            "Arjun", "Karthik", "Praveen", "Surya", "Vignesh", "Dinesh", "Harish", "Nithish", "Sathish", "Manoj",
            "Gokul", "Deepak", "Bharath", "Naveen", "Raghav", "Saran", "Ashwin", "Kavin", "Madesh", "Vasanth",
            "Ananya", "Divya", "Keerthi", "Priya", "Shruthi", "Nandhini", "Meera", "Aishwarya", "Kavya", "Pavithra",
            "Senthil", "Murugan", "Palani", "Balaji", "Suresh", "Ramesh", "Ganesh", "Mahesh", "Yogesh", "Lokesh",
            "Abhinav", "Adithya", "Akash", "Amith", "Anand", "Balakrishnan", "Chandru", "Dhanush", "Elango", "Feroz",
            "Gayathri", "Harini", "Indhu", "Janani", "Kalaivani", "Lakshmi", "Madhavi", "Nithya", "Oviya", "Pooja",
            "Prakash", "Rajesh", "Sanjay", "Saravanan", "Selvam", "Shankar", "Siva", "Subash", "Sudhakar", "Tamil",
            "Tharun", "Udhay", "Varun", "Velmurugan", "Venkat", "Vijay", "Vishal", "Yuvaraj", "Zafar", "Imran",
            "Swathi", "Revathi", "Roshni", "Sangeetha", "Sneha", "Vidhya", "Yamini", "Bhavana", "Deepika", "Eswari",
            "Goutham", "Hemanth", "Jeeva", "Kishore", "Lingesh", "Nikhil", "Pranav", "Rohith", "Sriram", "Vikram"
    };

    static final String[] LAST_NAMES = {
            "Subramanian", "Natarajan", "Kandasamy", "Sundaram", "Krishnan", "Ramachandran", "Sengottaiyan",
            "Palanisamy", "Murugesan", "Rangasamy", "Shanmugam", "Arumugam", "Thirumalai", "Gopalakrishnan",
            "Velusamy", "Marimuthu", "Rajendran", "Selvaraj", "Periyasamy", "Duraisamy", "Balasubramanian",
            "Chinnasamy", "Nachimuthu", "Venkatesh", "Kannan", "Babu", "Prabhu", "Kumar", "Raja", "Menon",
            "Iyer", "Nair", "Pillai", "Chettiar", "Gounder", "Madhavan", "Shetty", "Farooq", "Basha", "Mani"
    };

    // Exact requested geographic counts = 45 + 25 + 10 + 8 + 7 + 5 = 100
    static final String[] DISTRICTS = expand(
            new String[]{"COIMBATORE", "POLLACHI", "TIRUPPUR", "METTUPALAYAM", "UDUMALPET", "ERODE"},
            new int[]{45, 25, 10, 8, 7, 5}
    );

    // Exact requested primary sports = 30 + 25 + 15 + 10 + 8 + 5 + 4 + 3 = 100
    static final String[] SPORTS = expand(
            new String[]{"CRICKET", "FOOTBALL", "VOLLEYBALL", "BADMINTON", "BASKETBALL", "TENNIS", "HOCKEY", "TABLE_TENNIS"},
            new int[]{30, 25, 15, 10, 8, 5, 4, 3}
    );

    static final String[] SKILLS = {"BEGINNER", "INTERMEDIATE", "INTERMEDIATE", "COMPETITIVE", "SEMI_PRO"};
    static final String[] AVAILS = {
            "Weekday evenings (6–9 PM)", "Weekend mornings (6–10 AM)", "Weekend evenings (5–8 PM)",
            "Flexible availability", "Occasionally available on Sundays", "Tue/Thu evenings & Sat morning"
    };
    static final String[] TEMP_AVAILS = {
            "Available This Weekend", "Free Friday Evening", "Ready for Friendly", "Open for Sub Slot", ""
    };

    static final String[] BIO_OPENERS = {
            "Weekend cricketer", "Evening turf regular", "Passionate local player", "College sports enthusiast",
            "Corporate league athlete", "Morning fitness & game lover", "Competitive district player", "Friendly match organiser",
            "All-round sports fan", "Community club volunteer", "Early-morning runner & player", "Neighbourhood pickup captain",
            "Consistent teammate", "Casual weekend athlete", "Dedicated training partner", "Match-day strategist",
            "Fast-paced game fan", "Calm under pressure", "Team-first sports lover", "Local ground regular"
    };
    static final String[] BIO_MIDDLES = {
            "always up for well-organised games", "looking to build a reliable weekly squad",
            "focused on fair play and sharp coordination", "enjoying friendly competitive evenings",
            "happy to fill in as a guest when teams are short", "preferring confirmed slots and clear timings",
            "reconnecting with local players after work", "training regularly to sharpen fundamentals",
            "organising casual knockouts around town", "big on sportsmanship over loud arguments"
    };
    static final String[] BIO_CLOSERS = {
            "Ping me if you need one more.", "Reach out on PlayGrid anytime.", "Love playing under floodlights.",
            "Always brings extra water and backup gear.", "Respectful play and punctual check-ins guaranteed.",
            "Prefer 1–2 hour evening fixtures.", "Open to multi-match friendly series.", "Ready for weekend morning sessions.",
            "Always happy to welcome new players.", "Let's keep the local scene active!"
    };

    record TeamSpec(String name, String code, String sport, String fmtCode, String districtCode,
                    String clubKey, String planCode, String tagline, String ground, String primaryColor,
                    String secondaryColor, String motto, int targetMembers) {}

    // 17 realistic team-sport teams (6 Cricket, 5 Football, 3 Volleyball, 2 Basketball, 1 Hockey)
    // Badminton/Tennis/Table Tennis remain individual/doubles court games to respect domain rules.
    static final List<TeamSpec> TEAMS = List.of(
            // Cricket (6)
            new TeamSpec("Covai Strikers", "PG-BT-C01", "CRICKET", "CRICKET_BOX", "COIMBATORE", "CLUB1", "CLUB", "Weekend cricket regulars from Gandhipuram", "Peelamedu Ground", "#1B4332", "#C5F542", "Play fair, chase hard", 12),
            new TeamSpec("Pollachi Warriors", "PG-BT-C02", "CRICKET", "CRICKET_BOX", "POLLACHI", "CLUB2", "CLUB", "Sunday morning Pollachi turf & box cricket", "Mahalingapuram Ground", "#7C2D12", "#FDE68A", "Every ball counts", 11),
            new TeamSpec("Kongu Kings", "PG-BT-C03", "CRICKET", "CRICKET_BOX", "COIMBATORE", null, "PRO", "Competitive evening cricket across Kovai", "RS Puram Arena", "#1E3A8A", "#93C5FD", "Unity on the pitch", 14),
            new TeamSpec("Anaimalai Titans", "PG-BT-C04", "CRICKET", "CRICKET_BOX", "POLLACHI", "CLUB2", "CLUB", "Foothills cricket brotherhood", "Pollachi Bypass Turf", "#0F766E", "#99F6E4", "Strong finish always", 10),
            new TeamSpec("Tiruppur Chargers", "PG-BT-C05", "CRICKET", "CRICKET_BOX", "TIRUPPUR", "CLUB3", "CLUB", "Fast-scoring Tiruppur weekend squad", "Avinashi Road Box Arena", "#991B1B", "#FCA5A5", "Charge every over", 11),
            new TeamSpec("Udumalpet Royals", "PG-BT-C06", "CRICKET", "CRICKET_BOX", "UDUMALPET", null, "FREE", "Friendly town cricket squad", "Udumalpet Central Field", "#4C1D95", "#C4B5FD", "Respect the game", 9),
            // Football (5)
            new TeamSpec("Western Ghats United", "PG-BT-F01", "FOOTBALL", "FOOTBALL_5V5", "COIMBATORE", "CLUB1", "CLUB", "High-tempo 5v5 & 7v7 football collective", "Singanallur Turf", "#064E3B", "#C5F542", "Press together", 13),
            new TeamSpec("Kovai Thunder", "PG-BT-F02", "FOOTBALL", "FOOTBALL_5V5", "COIMBATORE", null, "ELITE", "Floodlit evening league squad", "Saravanampatti Arena", "#1E293B", "#F59E0B", "Pace and discipline", 16),
            new TeamSpec("Pollachi Phoenix", "PG-BT-F03", "FOOTBALL", "FOOTBALL_5V5", "POLLACHI", "CLUB2", "CLUB", "Rising Pollachi football community team", "Pollachi Green Hub", "#9A3412", "#FDBA74", "Never out of the game", 10),
            new TeamSpec("Covai Mainthans", "PG-BT-F04", "FOOTBALL", "FOOTBALL_5V5", "COIMBATORE", null, "PRO", "Local boys loving clean passing football", "Race Course Side Turf", "#14532D", "#86EFAC", "One touch, one team", 12),
            new TeamSpec("Erode Eagles", "PG-BT-F05", "FOOTBALL", "FOOTBALL_5V5", "ERODE", "CLUB3", "CLUB", "Regional friendly football travellers", "Erode Sports Park", "#0C4A6E", "#7DD3FC", "Play with heart", 9),
            // Volleyball (3)
            new TeamSpec("Southern Spartans", "PG-BT-V01", "VOLLEYBALL", "VOLLEYBALL_6V6", "COIMBATORE", "CLUB1", "CLUB", "Hard-hitting evening court volleyball", "Saibaba Colony Court", "#312E81", "#A5B4FC", "Rise and spike", 10),
            new TeamSpec("Mettupalayam Falcons", "PG-BT-V02", "VOLLEYBALL", "VOLLEYBALL_6V6", "METTUPALAYAM", null, "FREE", "Weekend community volleyball regulars", "Mettupalayam Hills Court", "#065F46", "#6EE7B7", "Cover every rally", 9),
            new TeamSpec("Western Blazers", "PG-BT-V03", "VOLLEYBALL", "VOLLEYBALL_6V6", "POLLACHI", null, "PRO", "Tournament-ready friendly volleyball six", "Pollachi Indoor Court", "#831843", "#F9A8D4", "Sharp sets, clean blocks", 11),
            // Basketball (2)
            new TeamSpec("Peelamedu Dunkers", "PG-BT-B01", "BASKETBALL", "BASKETBALL_5V5", "COIMBATORE", "CLUB1", "CLUB", "Full-court evening runs & scrimmages", "Peelamedu Hoop Zone", "#7C2D12", "#FDBA74", "Run the break", 10),
            new TeamSpec("Tiruppur Hoopers", "PG-BT-B02", "BASKETBALL", "BASKETBALL_5V5", "TIRUPPUR", "CLUB3", "CLUB", "Fast-transition pickup basketball crew", "Tiruppur Indoor Court", "#1E3A8A", "#BFDBFE", "Hustle wins", 8),
            // Hockey (1)
            new TeamSpec("Kovai Sticks XI", "PG-BT-H01", "HOCKEY", "HOCKEY_6V6", "COIMBATORE", "CLUB1", "CLUB", "Coimbatore grass & turf hockey enthusiasts", "RS Puram Hockey Field", "#0F172A", "#C5F542", "Control the midfield", 10)
    );

    record ClubSpec(String key, String code, String name, String districtCode, String tagline,
                    String ground, String description) {}

    static final List<ClubSpec> CLUBS = List.of(
            new ClubSpec("CLUB1", "PG-BC-01", "Covai Sports Collective", "COIMBATORE",
                    "Multi-sport Coimbatore club uniting cricket, football, volleyball, basketball & hockey.",
                    "Peelamedu Multi-Sport Complex", "Synthetic beta demonstration club connecting 5 local squads under one shared roster cap."),
            new ClubSpec("CLUB2", "PG-BC-02", "Pollachi Athletics Club", "POLLACHI",
                    "Pollachi community club for weekend cricket and football.",
                    "Mahalingapuram Sports Hub", "Synthetic beta club running organized friendly series around Pollachi & Anaimalai."),
            new ClubSpec("CLUB3", "PG-BC-03", "Kongu Multi-Sport Hub", "TIRUPPUR",
                    "Regional sports collective spanning Tiruppur and Erode.",
                    "Avinashi Road Arena", "Synthetic beta club coordinating inter-district matches across cricket, football & basketball.")
    );

    record VenueSpec(String name, String districtCode, String area, String address, double lat, double lon,
                     String desc, String r1Name, String r1Surface, int r1Cap, long r1Price, String[] r1Fmts,
                     String r2Name, String r2Surface, int r2Cap, long r2Price, String[] r2Fmts) {}

    static final List<VenueSpec> VENUES = List.of(
            new VenueSpec("Peelamedu Arena (BETA DEMO)", "COIMBATORE", "Peelamedu", "Demo Sports Lane 1, Peelamedu, Coimbatore (Fictional)", 11.0285, 77.0012,
                    "Beta demonstration facility with floodlit box cricket & 5v5 turf.", "Turf A (Cricket/Football)", "Artificial Turf", 22, 160000L, new String[]{"CRICKET_BOX", "FOOTBALL_5V5"}, "Turf B (5v5)", "Artificial Turf", 14, 140000L, new String[]{"FOOTBALL_5V5"}),
            new VenueSpec("RS Puram Multisport Hub (BETA DEMO)", "COIMBATORE", "RS Puram", "Demo Park Road 4, RS Puram, Coimbatore (Fictional)", 11.0080, 76.9502,
                    "Beta demonstration indoor & outdoor courts.", "Court 1 (Badminton/TT)", "Synthetic Mat", 4, 45000L, new String[]{"BADMINTON_SINGLES", "BADMINTON_DOUBLES", "TABLE_TENNIS_SINGLES", "TABLE_TENNIS_DOUBLES"}, "Hockey & Turf Field", "Hybrid Turf", 22, 180000L, new String[]{"HOCKEY_6V6", "FOOTBALL_5V5"}),
            new VenueSpec("Singanallur Pitch Park (BETA DEMO)", "COIMBATORE", "Singanallur", "Demo Tank Road 9, Singanallur (Fictional)", 10.9990, 77.0265,
                    "Beta demonstration cricket & volleyball complex.", "Cricket Box 1", "Artificial Turf", 22, 150000L, new String[]{"CRICKET_BOX"}, "Volleyball Sand Court", "Sand", 14, 60000L, new String[]{"VOLLEYBALL_6V6"}),
            new VenueSpec("Pollachi Green Grounds (BETA DEMO)", "POLLACHI", "Mahalingapuram", "Demo Anaimalai Road 3, Pollachi (Fictional)", 10.6625, 77.0061,
                    "Beta demonstration Pollachi sports turf.", "Main Pitch", "Artificial Turf", 22, 140000L, new String[]{"CRICKET_BOX", "FOOTBALL_5V5"}, "Court A (Volleyball)", "Outdoor Acrylic", 14, 50000L, new String[]{"VOLLEYBALL_6V6"}),
            new VenueSpec("Anaimalai Foothills Turf (BETA DEMO)", "POLLACHI", "Anaimalai Road", "Demo Foothills Lane, Pollachi (Fictional)", 10.6490, 76.9912,
                    "Beta demonstration evening cricket & badminton venue.", "Box Cricket Arena", "Artificial Turf", 20, 120000L, new String[]{"CRICKET_BOX"}, "Badminton Hall 1", "Wood", 4, 40000L, new String[]{"BADMINTON_SINGLES", "BADMINTON_DOUBLES"}),
            new VenueSpec("Tiruppur Courts & Turf (BETA DEMO)", "TIRUPPUR", "Avinashi Road", "Demo College Road 7, Tiruppur (Fictional)", 11.1112, 77.3389,
                    "Beta demonstration basketball & cricket venue.", "Basketball Full Court", "Acrylic", 14, 70000L, new String[]{"BASKETBALL_5V5"}, "Cricket Box Turf", "Artificial Turf", 22, 145000L, new String[]{"CRICKET_BOX"}),
            new VenueSpec("Mettupalayam Sports Club (BETA DEMO)", "METTUPALAYAM", "Town Hall", "Demo Hills View Road, Mettupalayam (Fictional)", 11.3012, 76.9422,
                    "Beta demonstration volleyball & tennis courts.", "Tennis Court 1", "Clay", 4, 55000L, new String[]{"TENNIS_SINGLES", "TENNIS_DOUBLES"}, "Volleyball Arena", "Outdoor Clay", 14, 45000L, new String[]{"VOLLEYBALL_6V6"}),
            new VenueSpec("Erode & Udumalpet Park (BETA DEMO)", "ERODE", "Perundurai Road", "Demo Ring Road 5, Erode (Fictional)", 11.3435, 77.7155,
                    "Beta demonstration multipurpose turf & TT hall.", "Football Turf 1", "Artificial Turf", 16, 130000L, new String[]{"FOOTBALL_5V5"}, "Table Tennis Room", "Indoor Vinyl", 4, 30000L, new String[]{"TABLE_TENNIS_SINGLES", "TABLE_TENNIS_DOUBLES"})
    );

    static final String[] POST_TEMPLATES = {
            "Anyone up for a friendly %s session near %s this Sunday morning? Need 2 reliable players! #PlayGridBeta #MatchDay",
            "Solid practice session with %s tonight. Footwork and passing felt sharp before the weekend! #%s #MatchDay",
            "Looking for an intermediate %s partner around %s on weekday evenings. Ping me on PlayGrid! #LookingForTeam",
            "%s are recruiting two dependable regulars for upcoming friendly fixtures. Fair play only! #%s #PlayGridBeta",
            "What a close %s match at %s today! Huge respect to both squads — zero arguments, pure sport. #MatchDay",
            "Any %s teams free for a 2-hour evening slot near %s next Saturday? Happy to split turf 50/50. #PlayGridBeta",
            "Quick shoutout to %s — lighting and pitch condition were awesome tonight. Smooth check-in too! #PlayGridBeta",
            "Sunday morning weather in %s looks perfect for %s. Who's lacing up? Drop your availability below!",
            "Macha, anyone free for casual %s tomorrow after 6:30 PM in %s? Just good vibes and exercise. #PlayGridBeta",
            "Testing our new lineup rotation for %s — playing 8v8 this week with our full squad backing. #%s #MatchDay",
            "Best %s warm-up drills for players returning after a break? Drop your tips for our %s group!",
            "Posted an open contract for a home-and-away %s friendly series. Message %s officially if interested! #PlayGridBeta",
            "Finally completed my profile checklist and unlocked a clean stadium header. Ready to play in %s! #PlayGridBeta",
            "Just finished 5 straight weekend %s games with zero last-minute dropouts. Reliability really matters! #MatchDay",
            "Looking to join a permanent %s squad near %s — happy to start as a temporary guest first. #LookingForTeam"
    };

    static final String[] COMMENTS = {
            "Is there still a spot available for this weekend?",
            "What time are you planning to start the session?",
            "Our squad is free Sunday morning — sent you a note!",
            "Which turf / court are you playing at? Parking easy there?",
            "Good game everyone! Really enjoyed the sportsmanship today.",
            "I'm interested — can I join as a guest for practice first?",
            "Count me in if it's after 6:30 PM on weekdays.",
            "Same here, last week's lighting there was super crisp.",
            "We're looking for an 8v8 friendly next Saturday too!",
            "Great rotation ideas — consistency always beats rushing.",
            "Count our Pollachi regulars in next time you host a morning run.",
            "Check the open contract board, we posted a matching slot!",
            "Thanks for organising cleanly with clear split details.",
            "How many players per side are you locking in?"
    };

    static final String[] REPLIES = {
            "Yes, one slot is still open! Send a quick message so we can confirm.",
            "Planning 7:00 AM sharp so we finish before the sun gets strong.",
            "Sounds good — check your PlayGrid notifications for the invite.",
            "Parking is right next to the gate, super convenient.",
            "Appreciate it! Let's schedule a rematch next month.",
            "Definitely, come join Tuesday's warm-up session!",
            "We locked 8 per side with 2 rolling substitutes.",
            "Just saw your contract proposal — reviewing with our co-admin now."
    };

    static final String[] DM_LINES = {
            "Hey, are you free for a quick evening game this week?",
            "Saw your profile on PlayGrid — looking for a reliable player for Sunday.",
            "Turf is confirmed at 7 PM. Sharing equal split ₹800 each side.",
            "Can we shift kickoff by 30 minutes? Two of our guys finish work at 6:30.",
            "Revised contract v2 is up — please review and accept when free.",
            "Everyone checked in on time today, super smooth match!",
            "Great match! Let's lock a return fixture next weekend.",
            "Are you okay playing as a guest this Friday before joining permanently?",
            "Bringing two spare balls and first-aid kit tonight.",
            "Practice starts at 6:15 PM sharp — warm-up jog first."
    };

    static final String[] WALLPAPERS = {
            "DEFAULT", "TURF_DOODLE", "NIGHT_PITCH", "SLATE_GRID",
            "WARM_SAND", "OCEAN_MIST", "LIME_PULSE", "MINIMAL_DOTS"
    };

    static String positionFor(String sport, int i) {
        return switch (sport) {
            case "CRICKET" -> new String[]{"Opening Batter", "Middle Order", "All-Rounder", "Pace Bowler", "Spinner", "Wicket Keeper"}[i % 6];
            case "FOOTBALL" -> new String[]{"Goalkeeper", "Defender", "Midfielder", "Winger", "Forward", "Utility"}[i % 6];
            case "VOLLEYBALL" -> new String[]{"Setter", "Outside Hitter", "Middle Blocker", "Libero", "Opposite"}[i % 5];
            case "BASKETBALL" -> new String[]{"Point Guard", "Shooting Guard", "Small Forward", "Power Forward", "Center"}[i % 5];
            case "HOCKEY" -> new String[]{"Goalkeeper", "Fullback", "Midfielder", "Forward"}[i % 4];
            default -> new String[]{"Right-handed", "Left-handed", "All-court"}[i % 3];
        };
    }

    static String cityLabel(String code) {
        return switch (code) {
            case "COIMBATORE" -> "Coimbatore";
            case "POLLACHI" -> "Pollachi";
            case "TIRUPPUR" -> "Tiruppur";
            case "METTUPALAYAM" -> "Mettupalayam";
            case "UDUMALPET" -> "Udumalpet";
            case "ERODE" -> "Erode";
            default -> "Coimbatore";
        };
    }

    static String[] expand(String[] vals, int[] counts) {
        int total = 0;
        for (int c : counts) total += c;
        String[] out = new String[total];
        int p = 0;
        for (int i = 0; i < vals.length; i++) {
            for (int j = 0; j < counts[i]; j++) out[p++] = vals[i];
        }
        return out;
    }
}
