/** Tài khoản và quyền: ai vào được, và vào rồi thì được làm gì. */

import {useState} from 'react';
import {useTranslation} from 'react-i18next';
import TabPage from '../../components/TabPage';
import Accounts from './users/Accounts';
import Members from './access/Members';
import Roles from './access/Roles';
import Addresses from './access/Addresses';

const Account = () => {
    const {t} = useTranslation();
    const [space, setSpace] = useState('');

    return (
        <TabPage
            path='/account'
            title={t('admin.title')}
            screens={[
                {key: 'accounts', needs: 'accounts_manage', children: <Accounts />},
                {key: 'members', needs: 'graphspace_members_manage', children: <Members space={space} onSpace={setSpace} />},
                {key: 'roles', needs: 'graphspace_members_manage', children: <Roles space={space} onSpace={setSpace} />},
                {key: 'addresses', needs: 'accounts_manage', children: <Addresses />},
            ]}
        />
    );
};

export default Account;
