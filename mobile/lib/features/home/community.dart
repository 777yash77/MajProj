import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import '../../core/config.dart';
import '../auth/auth_provider.dart';
import '../onboarding/setup.dart' show sports;
import 'messages.dart' show Compose;

class Community extends ConsumerStatefulWidget {
  const Community({super.key});
  @override
  ConsumerState<Community> createState() => _Community();
}

class _Community extends ConsumerState<Community> {
  String category = 'FOR_YOU', sport = '', query = '';
  final posts = <Data>[];
  int generation = 0;
  bool busy = false, more = true;
  String? error;
  Timer? timer;
  final scroll = ScrollController();
  final pending = <String>{};
  @override
  void initState() {
    super.initState();
    fetch();
  }

  @override
  void dispose() {
    timer?.cancel();
    scroll.dispose();
    super.dispose();
  }

  Future<void> fetch({bool reset = false}) async {
    if (reset) {
      generation++;
      more = true;
      if (scroll.hasClients) scroll.jumpTo(0);
    } else if (busy || !more) return;
    final gen = generation;
    setState(() {
      busy = true;
      error = null;
      if (reset) posts.clear();
    });
    try {
      final result =
          rows(await ref.read(apiClientProvider).get('/posts', query: {
        'audience': category,
        'sport': sport,
        'q': query,
        if (posts.isNotEmpty) 'before': posts.last['cursor']
      }));
      if (!mounted || generation != gen) return;
      final known = posts.map((p) => p['id']).toSet();
      setState(() {
        posts.addAll(result.where((p) => known.add(p['id'])));
        more = result.length == 20;
      });
    } catch (e) {
      if (mounted && generation == gen) setState(() => error = errorText(e));
    } finally {
      if (mounted && generation == gen) setState(() => busy = false);
    }
  }

  Future<void> react(Data p, String action, String key) async {
    final id = p['id'] as String;
    final opKey = '$id:$action';
    if (!pending.add(opKey)) return;
    final enabled = p[key] != true;
    void apply(bool value) {
      p[key] = value;
      if (action == 'like') p['likes'] += value ? 1 : -1;
      if (action == 'follow') {
        for (final other
            in posts.where((o) => o['authorUserId'] == p['authorUserId'])) {
          other[key] = value;
        }
      }
    }

    setState(() => apply(enabled));
    try {
      final r = await ref
          .read(apiClientProvider)
          .put('/posts/$id/$action?enabled=$enabled', {});
      if (mounted)
        setState(() {
          p[key] = r['enabled'];
          p['likes'] = r['likes'];
        });
    } catch (e) {
      if (mounted) {
        setState(() => apply(!enabled));
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(errorText(e))));
      }
    } finally {
      pending.remove(opKey);
    }
  }

  @override
  Widget build(BuildContext context) => Column(children: [
        SizedBox(
            height: 52,
            child: ListView(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.symmetric(horizontal: 12),
                children: [
                  for (final key in [
                    'FOR_YOU',
                    'FOLLOWING',
                    'DISTRICT',
                    'STATE',
                    'NATIONAL',
                    'LATEST',
                    'SAVED'
                  ])
                    Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: ChoiceChip(
                            label: Text(key.replaceAll('_', ' ')),
                            selected: key == category,
                            onSelected: (_) {
                              category = key;
                              fetch(reset: true);
                            }))
                ])),
        Padding(
            padding: const EdgeInsets.all(8),
            child: Row(children: [
              Expanded(
                  child: Field('Search #tags', query, (v) {
                timer?.cancel();
                timer = Timer(const Duration(milliseconds: 300), () {
                  query = v;
                  fetch(reset: true);
                });
              })),
              const SizedBox(width: 8),
              Expanded(
                  child: Choice(
                      'Sport',
                      {'': 'All', for (final key in sports.keys) key: key},
                      sport, (v) {
                sport = v;
                fetch(reset: true);
              })),
              IconButton(
                  tooltip: 'Publish',
                  icon: const Icon(Icons.edit_outlined),
                  onPressed: () async {
                    final audience = ['NATIONAL', 'STATE'].contains(category)
                        ? category
                        : 'DISTRICT';
                    final saved = await Navigator.push(context,
                        MaterialPageRoute(builder: (_) => Compose(audience)));
                    if (mounted && saved == true) {
                      category = audience;
                      fetch(reset: true);
                    }
                  })
            ])),
        Expanded(
            child: RefreshIndicator(
                onRefresh: () => fetch(reset: true),
                child: NotificationListener<ScrollNotification>(
                    onNotification: (n) {
                      if (n.metrics.extentAfter < 420 &&
                          error == null &&
                          !busy &&
                          more) {
                        scheduleMicrotask(() {
                          if (mounted) fetch();
                        });
                      }
                      return false;
                    },
                    child: ListView.builder(
                        controller: scroll,
                        physics: const AlwaysScrollableScrollPhysics(),
                        padding: const EdgeInsets.all(12),
                        itemCount: posts.length + 1,
                        itemBuilder: (_, i) {
                          if (i == posts.length)
                            return busy
                                ? const LinearProgressIndicator()
                                : error != null
                                    ? TextButton(
                                        onPressed: fetch,
                                        child: Text('$error · Retry'))
                                    : posts.isEmpty
                                        ? const Text('No posts yet.')
                                        : more
                                            ? TextButton(
                                                onPressed: fetch,
                                                child: const Text('More'))
                                            : const SizedBox.shrink();
                          final p = posts[i];
                          return Panel([
                            Row(children: [
                              Expanded(
                                child: Wrap(
                                  spacing: 6,
                                  crossAxisAlignment: WrapCrossAlignment.center,
                                  children: [
                                    TitleText(p['authorName']),
                                    if (p['isBetaBot'] == true)
                                      const Chip(
                                        label: Text('Beta Bot User',
                                            style: TextStyle(fontSize: 10)),
                                        visualDensity: VisualDensity.compact,
                                        padding: EdgeInsets.zero,
                                      ),
                                  ],
                                ),
                              ),
                              if (p['mine'] != true)
                                TextButton(
                                    onPressed: () =>
                                        react(p, 'follow', 'following'),
                                    child: Text(p['following'] == true
                                        ? 'Following'
                                        : 'Follow'))
                            ]),
                            Text(
                                "${p['sportCode']} · ${p['postType']} · ${localTime(p['createdAt'])}",
                                style: Theme.of(context).textTheme.bodySmall),
                            Text(p['body']),
                            if ((p['photoDescription'] ?? '') != '')
                              ClipRRect(
                                  borderRadius: BorderRadius.circular(10),
                                  child: Image.network(
                                      "${AppConfig.apiBaseUrl}/posts/${p['id']}/photo",
                                      cacheWidth: 640,
                                      height: 190,
                                      fit: BoxFit.cover,
                                      semanticLabel: p['photoDescription'],
                                      errorBuilder: (_, __, ___) =>
                                          Text(p['photoDescription']))),
                            Wrap(children: [
                              TextButton.icon(
                                  onPressed: () => react(p, 'like', 'liked'),
                                  icon: Icon(p['liked'] == true
                                      ? Icons.favorite
                                      : Icons.favorite_outline),
                                  label: Text("${p['likes']}")),
                              IconButton(
                                  tooltip: 'Bookmark',
                                  onPressed: () =>
                                      react(p, 'bookmark', 'saved'),
                                  icon: Icon(p['saved'] == true
                                      ? Icons.bookmark
                                      : Icons.bookmark_outline)),
                              IconButton(
                                  tooltip: 'Copy post',
                                  onPressed: () => Clipboard.setData(ClipboardData(
                                      text:
                                          "${p['authorName']} · ${p['body']}")),
                                  icon: const Icon(Icons.share_outlined)),
                              if (p['mine'] != true)
                                TextButton(
                                    onPressed: () async {
                                      try {
                                        await ref
                                            .read(apiClientProvider)
                                            .post('/reports', body: {
                                          'targetType': 'POST',
                                          'targetId': p['id'],
                                          'reasonCode': 'COMMUNITY'
                                        });
                                        if (mounted)
                                          setState(() => posts.remove(p));
                                      } catch (e) {
                                        if (context.mounted)
                                          ScaffoldMessenger.of(context)
                                              .showSnackBar(SnackBar(
                                                  content: Text(errorText(e))));
                                      }
                                    },
                                    child: const Text('Report'))
                            ]),
                            Discussion(p, () => setState(() {}),
                                key: ValueKey(p['id']))
                          ], key: ValueKey(p['id']));
                        }))))
      ]);
}

class Discussion extends ConsumerStatefulWidget {
  final Data post;
  final VoidCallback update;
  const Discussion(this.post, this.update, {super.key});
  @override
  ConsumerState<Discussion> createState() => _Discussion();
}

class _Discussion extends ConsumerState<Discussion> {
  final input = TextEditingController();
  Data? parent;
  String? sending;
  @override
  void dispose() {
    input.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final p = widget.post, path = "/posts/${p['id']}/comments";
    return ExpansionTile(title: Text("${p['comments']} replies"), children: [
      Remote(
          path,
          (data) => Column(children: [
                for (final c in rows(data))
                  ListTile(
                      title: Text(c['isBetaBot'] == true
                          ? "${c['authorName']} · Beta Bot User"
                          : c['authorName']),
                      subtitle: Text(c['body']),
                      onTap: () => setState(() => parent = c))
              ])),
      if (parent != null)
        TextButton(
            onPressed: () => setState(() => parent = null),
            child: Text("Replying to ${parent!['authorName']} ×")),
      if (sending != null) Text('$sending · Sending…'),
      TextField(
          controller: input,
          decoration: const InputDecoration(labelText: 'Add a comment')),
      ActionButton('Reply', (api) async {
        final body = input.text.trim();
        if (body.isEmpty) return 'Write a comment first.';
        setState(() => sending = body);
        p['comments']++;
        widget.update();
        try {
          await api.post(path, body: {'body': body, 'parentId': parent?['id']});
          if (mounted) {
            FocusScope.of(context).unfocus();
            setState(() {
              input.clear();
              parent = null;
            });
          }
          return 'Posted.';
        } catch (_) {
          p['comments']--;
          if (mounted) widget.update();
          rethrow;
        } finally {
          if (mounted) setState(() => sending = null);
        }
      }, refresh: [path])
    ]);
  }
}
