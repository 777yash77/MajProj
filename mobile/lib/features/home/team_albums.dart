import 'dart:typed_data';
import 'package:dio/dio.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

final photoBytes =
    FutureProvider.autoDispose.family<Uint8List, String>((ref, path) async {
  ref.watch(authProvider.select((s) => s.valueOrNull?.userId));
  final cancel = CancelToken();
  ref.onDispose(() => cancel.cancel());
  final response = await ref.watch(apiClientProvider).dio.get<List<int>>(path,
      options: Options(responseType: ResponseType.bytes), cancelToken: cancel);
  return Uint8List.fromList(response.data!);
});

class TeamAlbums extends ConsumerStatefulWidget {
  final String teamId;
  final bool manage;
  const TeamAlbums(this.teamId, {super.key, required this.manage});
  @override
  ConsumerState<TeamAlbums> createState() => _AlbumState();
}

class _AlbumState extends ConsumerState<TeamAlbums> {
  int offset = 0;
  bool featured = false;
  bool busy = false;
  String get base => '/teams/${widget.teamId}/albums';
  String get path => '$base?offset=$offset';

  Future<void> change(Data item, String key) async {
    setState(() => busy = true);
    try {
      await ref.read(apiClientProvider).put('$base/${item['id']}', {
        for (final field in ['cover', 'featured'])
          field: field == key ? item[field] != true : item[field] == true
      });
      if (mounted) ref.invalidate(resources(path));
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(errorText(e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final actor = ref.watch(authProvider).valueOrNull?.userId;
    return Scaffold(
      appBar: AppBar(title: const Text('Team albums'), actions: [
        IconButton(
            tooltip: 'Reload photos',
            onPressed: () => ref.invalidate(resources(path)),
            icon: const Icon(Icons.refresh))
      ]),
      body: actor == null
          ? const Center(child: Text('Sign in to see photos.'))
          : Remote(path, (raw) {
              final page = rows(raw);
              final list = page
                  .where((item) => !featured || item['featured'] == true)
                  .toList();
              return ListView.builder(
                  key: ValueKey((offset, featured, actor)),
                  padding: const EdgeInsets.all(16),
                  itemCount: list.length + 2,
                  itemBuilder: (context, i) {
                    if (i == 0)
                      return Wrap(children: [
                        FilterChip(
                            label: const Text('Featured'),
                            selected: featured,
                            onSelected: (v) => setState(() => featured = v)),
                        if (offset > 0)
                          TextButton(
                              onPressed: () => setState(() => offset -= 48),
                              child: const Text('Newer photos')),
                      ]);
                    if (i > list.length)
                      return Column(children: [
                        if (list.isEmpty)
                          const Text('No matching photos on this page.'),
                        if (page.length == 48)
                          TextButton(
                              onPressed: () => setState(() => offset += 48),
                              child: const Text('Older photos')),
                      ]);
                    final p = list[i - 1];
                    return Panel([
                      Text(
                          "${p['album']} · ${p['membersOnly'] == true ? 'Members only' : 'Players'}"),
                      InkWell(
                          onTap: () => Navigator.of(context).push(
                              MaterialPageRoute<void>(
                                  builder: (_) =>
                                      _Viewer(base, list, i - 1, actor))),
                          child: AspectRatio(
                              aspectRatio: 16 / 9,
                              child: _Picture(base, p, false))),
                      Text(p['caption']),
                      Text(localTime(p['createdAt'])),
                      if (widget.manage)
                        Wrap(children: [
                          TextButton(
                              onPressed:
                                  busy ? null : () => change(p, 'featured'),
                              child: Text(p['featured'] == true
                                  ? 'Unfeature'
                                  : 'Feature')),
                          TextButton(
                              onPressed: busy ? null : () => change(p, 'cover'),
                              child: Text(p['cover'] == true
                                  ? 'Clear cover'
                                  : 'Set cover')),
                        ]),
                    ]);
                  });
            }),
    );
  }
}

class _Viewer extends ConsumerStatefulWidget {
  final String base, actor;
  final List<Data> items;
  final int start;
  const _Viewer(this.base, this.items, this.start, this.actor);
  @override
  ConsumerState<_Viewer> createState() => _ViewerState();
}

class _ViewerState extends ConsumerState<_Viewer> {
  late final controller = PageController(initialPage: widget.start);
  @override
  void dispose() {
    controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final actor = ref.watch(authProvider).valueOrNull?.userId;
    return Scaffold(
        appBar: AppBar(title: const Text('Photo viewer')),
        body: actor != widget.actor
            ? const SizedBox.shrink()
            : SafeArea(
                child: PageView.builder(
                    controller: controller,
                    itemCount: widget.items.length,
                    itemBuilder: (context, i) {
                      final item = widget.items[i];
                      return Column(children: [
                        Expanded(
                            child: InteractiveViewer(
                                child: _Picture(widget.base, item, true))),
                        Padding(
                            padding: const EdgeInsets.all(16),
                            child: Text(
                                "${i + 1} / ${widget.items.length} · ${item['caption']}",
                                maxLines: 3,
                                overflow: TextOverflow.ellipsis)),
                      ]);
                    })));
  }
}

class _Picture extends ConsumerWidget {
  final String base;
  final Data photo;
  final bool full;
  const _Picture(this.base, this.photo, this.full);
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final source = photoBytes("$base/${photo['id']}?thumb=${!full}");
    return ref.watch(source).when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (_, __) => Center(
            child: TextButton(
                onPressed: () => ref.invalidate(source),
                child: const Text('Retry photo'))),
        data: (bytes) => Image.memory(bytes,
            fit: full ? BoxFit.contain : BoxFit.cover,
            semanticLabel: photo['caption'],
            errorBuilder: (_, __, ___) =>
                const Center(child: Text('Image unavailable'))));
  }
}
