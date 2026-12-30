import '../../core/match_icon.dart';
import 'dart:math';
import '../../core/api/api_client.dart' show PlayGridApiException;
import 'package:dio/dio.dart';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import '../../core/live.dart';
import '../auth/auth_provider.dart';
import '../onboarding/setup.dart' show sports;

class Messages extends ConsumerStatefulWidget {
  const Messages({super.key});
  @override
  ConsumerState<Messages> createState() => _Messages();
}

class _Messages extends ConsumerState<Messages> {
  String q = '', to = '', kind = 'TEAM_GROUP';
  String? from, player, booking;
  void open(Data item) =>
      Navigator.push(context, MaterialPageRoute(builder: (_) => Thread(item)));
  @override
  Widget build(BuildContext context) {
    listenForUpdates(ref, () => ref.invalidate(resources('/conversations')));
    return Column(children: [
      Padding(
          padding: const EdgeInsets.all(12),
          child: Field('Search messages', q,
              (v) => setState(() => q = v.toLowerCase()))),
      Expanded(
          child: Remote('/conversations', (data) {
        final chats = rows(data)
            .where((t) =>
                "${t['title']} ${t['preview']}".toLowerCase().contains(q))
            .toList();
        return ListView.builder(
            itemCount: chats.length + 1,
            itemBuilder: (_, index) {
              if (index == 0)
                return ExpansionTile(
                    title: const Text('New conversation'),
                    leading: const Icon(Icons.edit_outlined),
                    children: [
                      Padding(
                          padding: const EdgeInsets.all(12),
                          child: Column(spacing: 10, children: [
                            Choice(
                                'Channel',
                                const {
                                  'TEAM_GROUP': 'Squad',
                                  'TEAM_OFFICIAL_DM': 'Official team',
                                  'PLAYER_DM': 'Player',
                                  'VENUE': 'Venue'
                                },
                                kind,
                                (v) => setState(() => kind = v)),
                            if (kind.startsWith('TEAM'))
                              Remote(
                                  '/teams/mine',
                                  (d) => Choice(
                                      'Your team',
                                      names(rows(d)
                                          .where((t) =>
                                              kind == 'TEAM_GROUP' ||
                                              t['canManage'] == true)
                                          .toList()),
                                      from,
                                      (v) => setState(() => from = v))),
                            if (kind == 'TEAM_OFFICIAL_DM')
                              Remote(
                                  '/teams?size=50',
                                  (d) => Choice(
                                      'Opponent',
                                      names(d['items'])..remove(from),
                                      to,
                                      (v) => setState(() => to = v))),
                            if (kind == 'PLAYER_DM')
                              Remote(
                                  '/players?size=50',
                                  (d) => Choice(
                                      'Player',
                                      {
                                        for (final u in rows(d['items']))
                                          u['userId'] as String:
                                              u['displayName'] as String
                                      },
                                      player,
                                      (v) => setState(() => player = v))),
                            if (kind == 'VENUE')
                              Remote(
                                  '/bookings/mine',
                                  (d) => Choice(
                                      'Booking',
                                      {
                                        for (final u in rows(d))
                                          u['id'] as String:
                                              u['bookingRef'] as String
                                      },
                                      booking,
                                      (v) => setState(() => booking = v))),
                            ActionButton('Open conversation', (api) async {
                              final response = kind == 'VENUE'
                                  ? await api
                                      .post('/conversations/venue/$booking')
                                  : await api.post('/conversations', body: {
                                      'kind': kind,
                                      if (kind.startsWith('TEAM'))
                                        'teamAId': from,
                                      if (kind == 'TEAM_OFFICIAL_DM')
                                        'teamBId': to,
                                      if (kind == 'PLAYER_DM')
                                        'targetUserId': player
                                    });
                              final updated =
                                  rows(await api.get('/conversations'));
                              if (mounted)
                                open(updated.firstWhere(
                                    (t) => t['id'] == response['id']));
                              return 'Opened.';
                            }, refresh: const ['/conversations'])
                          ]))
                    ]);
              final t = chats[index - 1];
              return ListTile(
                  leading: Icon(t['kind'] == 'TEAM_OFFICIAL_DM'
                      ? Icons.verified_outlined
                      : Icons.chat_bubble_outline),
                  title: Text(t['title']),
                  subtitle: Text(t['preview'],
                      maxLines: 1, overflow: TextOverflow.ellipsis),
                  trailing: t['unread'] > 0
                      ? Text("${t['unread']} new")
                      : t['muted'] == true
                          ? const Icon(Icons.notifications_off_outlined)
                          : null,
                  onTap: () => open(t));
            });
      }))
    ]);
  }
}

String requestId() {
  final random = Random.secure();
  return 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replaceAllMapped(
      RegExp('x'), (_) => random.nextInt(16).toRadixString(16));
}

class Thread extends ConsumerStatefulWidget {
  final Data thread;
  const Thread(this.thread, {super.key});
  @override
  ConsumerState<Thread> createState() => _Thread();
}

class _Thread extends ConsumerState<Thread> {
  late final base = "/conversations/${widget.thread['id']}",
      path = '$base/messages';
  final input = TextEditingController(), scroll = ScrollController();
  List<Data> messages = [];
  String? photo, failure, clientId, read;
  late bool muted = widget.thread['muted'] == true;
  bool more = true, loading = false, again = false;
  @override
  void initState() {
    super.initState();
    load();
  }

  Future<void> load({bool older = false}) async {
    if (loading) {
      again = true;
      return;
    }
    loading = true;
    final api = ref.read(apiClientProvider);
    try {
      final batch = rows(await api.get(path,
              query: older ? {'before': messages.last['id']} : null))
          .reversed;
      if (!mounted) return;
      final combined = <String, Data>{
        for (final m
            in (older ? [...messages, ...batch] : [...batch, ...messages]))
          m['id']: m
      };
      final first = messages.isEmpty;
      final away = scroll.hasClients && scroll.offset > 60;
      final offset = away ? scroll.offset : 0.0,
          extent = away ? scroll.position.maxScrollExtent : 0.0;
      setState(() {
        messages = combined.values.toList();
        failure = null;
        if (first || older) more = batch.length == 40;
      });
      if (away && !older)
        WidgetsBinding.instance.addPostFrameCallback((_) {
          if (mounted && scroll.hasClients)
            scroll.jumpTo((offset + scroll.position.maxScrollExtent - extent)
                .clamp(0.0, scroll.position.maxScrollExtent));
        });
      if (messages.isNotEmpty && !away && read != messages.first['id']) {
        read = messages.first['id'];
        await api.post('$base/preferences', body: {'readThrough': read});
      }
    } catch (e) {
      if (mounted)
        setState(() {
          failure = errorText(e);
          if (e is PlayGridApiException && e.statusCode == 403) messages = [];
        });
    } finally {
      loading = false;
      if (mounted && again) {
        again = false;
        load();
      }
    }
  }

  @override
  void dispose() {
    input.dispose();
    scroll.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    listenForUpdates(ref, () => load());
    final t = widget.thread,
        official = t['kind'] == 'TEAM_OFFICIAL_DM',
        me = ref.watch(authProvider).valueOrNull?.userId;
    return Scaffold(
        appBar: AppBar(title: Text(t['title']), actions: [
          IconButton(
              tooltip: muted ? 'Unmute' : 'Mute',
              onPressed: () async {
                try {
                  await ref
                      .read(apiClientProvider)
                      .post('$base/preferences', body: {'muted': !muted});
                  if (mounted) {
                    setState(() => muted = !muted);
                    ref.invalidate(resources('/conversations'));
                  }
                } catch (e) {
                  if (mounted) setState(() => failure = errorText(e));
                }
              },
              icon: Icon(muted
                  ? Icons.notifications_off_outlined
                  : Icons.notifications_outlined))
        ]),
        body: SafeArea(
            child: Column(children: [
          if (failure != null)
            TextButton(onPressed: load, child: Text('$failure · Retry')),
          Expanded(
              child: ListView.builder(
                  controller: scroll,
                  reverse: true,
                  padding: const EdgeInsets.all(12),
                  itemCount: messages.length + 1,
                  itemBuilder: (_, i) {
                    if (i == messages.length)
                      return more && messages.isNotEmpty
                          ? TextButton(
                              onPressed: () => load(older: true),
                              child: const Text('Older messages'))
                          : const SizedBox.shrink();
                    final m = messages[i],
                        own = official
                            ? m['publicTeamId'] == t['publicTeamId']
                            : m['actingUserId'] == me;
                    return Align(
                        alignment:
                            own ? Alignment.centerRight : Alignment.centerLeft,
                        child: Container(
                            margin: const EdgeInsets.only(bottom: 10),
                            constraints: BoxConstraints(
                                maxWidth:
                                    MediaQuery.sizeOf(context).width * .8),
                            decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(10),
                                color: own
                                    ? Theme.of(context)
                                        .colorScheme
                                        .secondaryContainer
                                    : Theme.of(context).colorScheme.surface),
                            padding: const EdgeInsets.all(12),
                            child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                      official
                                          ? "${m['teamName']} · ${m['publicTeamId'] ?? ''}"
                                          : m['actingUserName'],
                                      style: const TextStyle(
                                          fontWeight: FontWeight.w800)),
                                  if (m['photo'] == true)
                                    Attachment("$path/${m['id']}/photo",
                                        key: ValueKey(m['id'])),
                                  QuickReveal(
                                      key: ValueKey(m['id']),
                                      child: Text(m['body'])),
                                  Text(
                                      "${localTime(m['createdAt'])}${m['seen'] == true ? ' · Read' : ''}",
                                      style: Theme.of(context)
                                          .textTheme
                                          .bodySmall),
                                  if (!own)
                                    PopupMenuButton<String>(
                                        onSelected: (value) async {
                                          try {
                                            final api =
                                                ref.read(apiClientProvider);
                                            if (value == 'Block') {
                                              await api.post('/me/blocks',
                                                  body: {
                                                    'blockedUserId':
                                                        m['actingUserId']
                                                  });
                                              if (context.mounted)
                                                Navigator.pop(context);
                                            } else {
                                              await api.post('/reports', body: {
                                                'targetType': 'MESSAGE',
                                                'targetId': m['id'],
                                                'reasonCode': 'CHAT'
                                              });
                                              if (context.mounted)
                                                ScaffoldMessenger.of(context)
                                                    .showSnackBar(
                                                        const SnackBar(
                                                            content: Text(
                                                                'Reported.')));
                                            }
                                          } catch (e) {
                                            if (mounted)
                                              setState(
                                                  () => failure = errorText(e));
                                          }
                                        },
                                        itemBuilder: (_) => [
                                              for (final option in [
                                                'Report',
                                                if (t['kind'] == 'PLAYER_DM')
                                                  'Block'
                                              ])
                                                PopupMenuItem(
                                                    value: option,
                                                    child: Text(option))
                                            ])
                                ])));
                  })),
          if (official) Text("Sending as ${t['publicTeamId']}"),
          Padding(
              padding: const EdgeInsets.all(8),
              child: Row(children: [
                IconButton(
                    tooltip: photo == null ? 'Attach image' : 'Remove image',
                    icon: Icon(photo == null
                        ? Icons.add_photo_alternate_outlined
                        : Icons.close),
                    onPressed: () async {
                      try {
                        final value = photo == null
                            ? await device.invokeMethod<String>('photo')
                            : null;
                        if (mounted)
                          setState(() {
                            photo = value;
                            clientId = null;
                          });
                      } on PlatformException {
                        if (mounted)
                          setState(() => failure = 'Could not open photo.');
                      }
                    }),
                Expanded(
                    child: TextField(
                        controller: input,
                        minLines: 1,
                        maxLines: 3,
                        onChanged: (_) => clientId = null,
                        decoration:
                            const InputDecoration(labelText: 'Message'))),
                ActionButton('Send', (api) async {
                  final body = input.text.trim();
                  if (body.isEmpty) return 'Write a message.';
                  final id = clientId ??= requestId();
                  await api.post(path, body: {
                    'body': body,
                    'clientId': id,
                    if (official) 'representingTeamId': t['teamId'],
                    if (photo != null) 'photo': photo
                  });
                  if (mounted) {
                    if (clientId == id) {
                      FocusScope.of(context).unfocus();
                      setState(() {
                        input.clear();
                        clientId = null;
                        photo = null;
                      });
                    }
                    await load();
                  }
                  return 'Sent.';
                }, refresh: const ['/conversations'])
              ]))
        ])));
  }
}

class Attachment extends ConsumerStatefulWidget {
  final String path;
  const Attachment(this.path, {super.key});
  @override
  ConsumerState<Attachment> createState() => _Attachment();
}

class _Attachment extends ConsumerState<Attachment> {
  late final image = ref.read(apiClientProvider).dio.get<List<int>>(widget.path,
      options: Options(responseType: ResponseType.bytes));
  @override
  Widget build(BuildContext context) => FutureBuilder(
      future: image,
      builder: (_, s) => s.hasData
          ? Image.memory(Uint8List.fromList(s.data!.data!),
              cacheWidth: 512, semanticLabel: 'Shared photo')
          : Text(s.hasError ? 'Image unavailable' : 'Loading image…'));
}

class Compose extends StatefulWidget {
  final String audience;
  const Compose(this.audience, {super.key});
  @override
  State<Compose> createState() => _Compose();
}

class _Compose extends State<Compose> {
  String? photo, team;
  String description = '';
  String kind = 'UPDATE', sport = 'FOOTBALL', body = '';
  @override
  Widget build(BuildContext context) => Scaffold(
      appBar: AppBar(title: Text('Post to ${widget.audience.toLowerCase()}')),
      body: SafeArea(
          child: ListView(padding: const EdgeInsets.all(16), children: [
        Panel([
          Choice(
              'Type',
              const {
                'UPDATE': 'Update',
                'INVITATION': 'Invitation',
                'TRAINING': 'Training',
                'RESULT': 'Result',
                'OPINION': 'Opinion',
                'VENUE': 'Venue update',
                'HIGHLIGHT': 'Highlight',
                'RECRUITMENT': 'Recruitment',
                'ANNOUNCEMENT': 'Announcement',
                'ACHIEVEMENT': 'Achievement'
              },
              kind,
              (v) => kind = v),
          Choice('Sport', {for (final key in sports.keys) key: key}, sport,
              (v) => sport = v),
          TextField(
              minLines: 4,
              maxLines: 8,
              maxLength: 2000,
              decoration: const InputDecoration(labelText: 'Share an update'),
              onChanged: (v) => body = v),
          Remote(
              '/teams/mine',
              (d) => Choice(
                  'Publish as',
                  {
                    '': 'Myself',
                    ...names(
                        rows(d).where((t) => t['canManage'] == true).toList())
                  },
                  team,
                  (v) => setState(() => team = v))),
          ActionButton(photo == null ? 'Add photo' : 'Remove photo', (_) async {
            final value = photo == null
                ? await device.invokeMethod<String>('photo')
                : null;
            if (mounted) setState(() => photo = value);
            return value == null ? 'No photo.' : 'Photo attached.';
          }),
          if (photo != null)
            Field('Describe this photo', description, (v) => description = v),
          ActionButton('Publish', (api) async {
            if (body.trim().isEmpty) return 'Write an update.';
            await api.post('/posts', body: {
              'body': body.trim(),
              'audience': widget.audience,
              'sportCode': sport,
              'postType': kind,
              if (team != null && team != '') 'teamId': team,
              if (photo != null) ...{
                'photo': photo,
                'photoDescription': description
              }
            });
            if (context.mounted) Navigator.pop(context, true);
            return 'Published.';
          }, refresh: ['/posts?audience=${widget.audience}'])
        ])
      ])));
}
