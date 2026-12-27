import {useState} from 'react';
import {Switch, Typography} from 'antd';
import {Trans, useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../api';
import c from '../index.module.scss';
import {API_BASE} from '../../../api/http/base';

const Code = ({children}) => <Typography.Paragraph copyable className={c.code}>{children}</Typography.Paragraph>;

/** Mở hoặc đóng cửa MCP, và chỉ cách nối trợ lý vào. */
const Mcp = ({open, onChange}) => {
    const {t} = useTranslation();
    const [busy, setBusy] = useState(false);
    const address = `${window.location.origin}${API_BASE}/mcp`;
    const change = async next => {
        setBusy(true);
        try {
            const answer = await api.ai.openMcp(next);
            if (answer?.status === 200) onChange();
        }
        finally {
            setBusy(false);
        }
    };
    return (
        <>
            <p className={c.note}>{t('ai.settings.mcp_note')}</p>
            <p>
                <Switch checked={open} loading={busy} aria-label={t('ai.settings.mcp_open')} onChange={change} /> {t('ai.settings.mcp_open')}
            </p>
            {open && (
                <div className={c.card}>
                    <p><Trans i18nKey='ai.settings.mcp_token' components={{profile: <Link to='/profile' />}} /></p>
                    <h4>{t('ai.settings.mcp_address')}</h4>
                    <Code>{address}</Code>
                    <h4>Claude Code</h4>
                    <Code>{`claude mcp add --transport http graph-platform ${address} --header "Authorization: Bearer <API token>"`}</Code>
                    <h4>{t('ai.settings.mcp_other')}</h4>
                    <Code>{JSON.stringify({mcpServers: {'graph-platform': {type: 'http', url: address, headers: {Authorization: 'Bearer <API token>'}}}}, null, 2)}</Code>
                </div>
            )}
        </>
    );
};

export default Mcp;
