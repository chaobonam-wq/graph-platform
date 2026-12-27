/** Mọi tài liệu của dự án, đọc ngay trong ứng dụng. */

import {useCallback, useEffect, useMemo} from 'react';
import {Link, Navigate, useLocation, useParams} from 'react-router-dom';
import {Anchor, Image, Spin} from 'antd';
import {ArrowRightOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import Markdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import LoadFailed from '../../components/LoadFailed';
import PageHeader from '../../components/PageHeader';
import useLoad from '../../customHook/request/useLoad';
import Code from './Code';
import Flow from './flow/Flow';
import {address, chapters, DOCUMENTS, GROUPS, HOME, slug} from './guide';
import c from './index.module.scss';

/** Chữ của một mục, kể cả phần in đậm hay in nghiêng bên trong. */
const words = node => node.value ?? node.children?.map(words).join('') ?? '';

/** Khối mã. Hai loại đặc biệt: `mo-phong` ghi tên một kịch bản mô phỏng, còn câu truy vấn ghi thêm chữ `thử` thì có nút mở sẵn câu đó ở trang Truy vấn. */
export const Block = ({node, children}) => {
    const {t} = useTranslation();
    const [code] = node.children;
    const text = words(code).trim();
    const language = code.properties?.className?.[0]?.replace('language-', '');
    if (language === 'mo-phong') return <Flow file={text} />;
    if (code.data?.meta !== 'thử') return <pre>{children}</pre>;
    return (
        <div className={c.runnable}>
            <pre>{children}</pre>
            <a href={`/gremlin?${new URLSearchParams({language, query: text})}`} target='_blank' rel='noreferrer'>{t('help.try_query')} <ArrowRightOutlined /></a>
        </div>
    );
};

/** Trang của ứng dụng thì chuyển tại chỗ, file của tài liệu thì tải về, còn trang web thì mở ở tab mới. */
export const Reference = ({href, children}) => {
    if (href.startsWith('#')) return <a href={href}>{children}</a>;
    if (href.startsWith('/help')) return <Link to={href}>{children}</Link>;
    return href.startsWith(HOME) && !href.endsWith('.html') ? <a href={href} download>{children}</a> : <a href={href} target='_blank' rel='noreferrer'>{children}</a>;
};

const parts = {
    // Tên trang đã có ở đầu trang.
    h1: () => null,
    h2: ({node, children}) => <h2 id={slug(words(node))}>{children}</h2>,
    h3: ({node, children}) => <h3 id={slug(words(node))}>{children}</h3>,
    // Khung ảnh là một khối, không được nằm trong đoạn văn.
    p: ({node, children}) => (node.children.some(child => child.tagName === 'img') ? <div>{children}</div> : <p>{children}</p>),
    img: ({src, alt}) => <Image className={c.picture} src={src} alt={alt} loading='lazy' />,
    a: Reference,
    pre: Block,
    table: ({children}) => <div className={c.table}><table>{children}</table></div>,
    // Số sau tên ngôn ngữ là số của dòng đầu tiên trong file thật: ```java 45
    code: ({node, className, children}) => <Code className={className} from={Number(node.data?.meta)}>{children}</Code>,
};

const read = async file => {
    const answer = await fetch(HOME + file);
    return answer.ok ? {status: 200, data: await answer.text()} : {status: answer.status};
};

const named = (t, {key, title}) => title ?? t(`help.${key}`);

/** Nhóm đang đọc thì mở sẵn, ở trang đầu tiên thì mở hết để thấy có những gì. Trang con chỉ hiện khi đang đọc trang cha của nó. */
const Documents = ({current}) => {
    const {t} = useTranslation();
    const shown = ({parent}) => !parent || parent === (current.parent ?? current);
    return (
        <nav className={c.documents} aria-label={t('help.documents')}>
            {GROUPS.map(({key, documents}) => (
                <details key={key} open={current === DOCUMENTS[0] || documents.includes(current)}>
                    <summary>{t(`help.${key}`)} <small>{t('help.pages', {number: documents.length})}</small></summary>
                    {documents.filter(shown).map(each => (
                        <Link key={each.key} to={each.to} className={each.parent && c.inner} aria-current={each === current ? 'page' : undefined}>{named(t, each)}</Link>
                    ))}
                </details>
            ))}
        </nav>
    );
};

const Reader = ({document: current}) => {
    const {t} = useTranslation();
    const {hash} = useLocation();
    const load = useCallback(() => read(current.file), [current]);
    const answer = useLoad(load);
    const text = answer.data;
    const contents = useMemo(() => chapters(text ?? '').map(({title, id}) => ({key: id, href: `#${id}`, title})), [text]);
    const group = GROUPS.find(({documents}) => documents.includes(current)).documents;
    const next = group[group.indexOf(current) + 1];
    const toAddress = useCallback(url => address(url, current.file), [current]);

    // Trình duyệt tìm mục trong địa chỉ ngay khi mở trang, lúc đó tài liệu chưa tải xong.
    useEffect(() => {
        if (text && hash) document.getElementById(decodeURIComponent(hash.slice(1)))?.scrollIntoView();
    }, [text, hash]);

    return (
        <div className={`workbench-card ${c.guide}`}>
            <aside>
                <Documents current={current} />
                {contents.length > 0 && (
                    <nav aria-label={t('help.contents')}>
                        <strong>{t('help.contents')}</strong>
                        <Anchor affix={false} offsetTop={80} items={contents} />
                    </nav>
                )}
            </aside>
            <div>
                <LoadFailed load={answer} />
                {answer.loading && <Spin className='workbench-page-loading' />}
                {text && <article><Markdown remarkPlugins={[remarkGfm]} urlTransform={toAddress} components={parts}>{text}</Markdown></article>}
                {text && next && <Link className={c.next} to={next.to}>{t('help.next', {name: named(t, next)})} <ArrowRightOutlined /></Link>}
            </div>
        </div>
    );
};

const Help = () => {
    const {t} = useTranslation();
    const {page = DOCUMENTS[0].key} = useParams();
    const current = DOCUMENTS.find(each => each.key === page);
    const note = `help.${current?.key}_note`;
    const {hash} = useLocation();

    // Sang tài liệu khác thì đọc từ đầu, không đứng ở chỗ đang đọc dở của tài liệu trước.
    useEffect(() => {
        if (!hash) window.scrollTo(0, 0);
    }, [current, hash]);

    if (!current) return <Navigate to='/help' replace />;
    return (
        <>
            <PageHeader title={named(t, current)} subTitle={t(note, {defaultValue: ''})} />
            <Reader key={current.key} document={current} />
        </>
    );
};

export default Help;
